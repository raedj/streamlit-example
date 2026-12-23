package com.polyglot.academy.core.service

import com.polyglot.academy.core.ai.AiCapability
import com.polyglot.academy.core.ai.AiOutcome
import com.polyglot.academy.core.ai.AiProvider
import com.polyglot.academy.core.ai.AiService
import com.polyglot.academy.core.ai.BudgetStatus
import com.polyglot.academy.core.ai.CloudBudgets
import com.polyglot.academy.core.model.ProviderLocation
import com.polyglot.academy.core.util.toLocalDate
import com.polyglot.academy.core.ai.ChatRequest
import com.polyglot.academy.core.ai.ConnectionStatus
import com.polyglot.academy.core.ai.ConnectionTestResult
import com.polyglot.academy.core.ai.CredentialSource
import com.polyglot.academy.core.ai.NetworkState
import com.polyglot.academy.core.ai.ProviderCatalog
import com.polyglot.academy.core.ai.ProviderConfig
import com.polyglot.academy.core.ai.ProviderId
import com.polyglot.academy.core.ai.RouteDecision
import com.polyglot.academy.core.ai.ProviderRouter
import com.polyglot.academy.core.ai.RoutingContext
import com.polyglot.academy.core.ai.SecretRedactor
import com.polyglot.academy.core.model.DataCategory
import com.polyglot.academy.core.repo.ProfileRepository
import com.polyglot.academy.core.repo.ProviderConfigRepository
import kotlinx.coroutines.sync.withLock
import com.polyglot.academy.core.repo.SecretStore
import com.polyglot.academy.core.util.TimeSource
import kotlinx.coroutines.flow.first

fun secretKeyFor(id: ProviderId) = "provider_api_key_${id.name.lowercase()}"

/** Bridges stored configuration, secrets, connectivity and the AI service. */
class ProviderService(
    private val configs: ProviderConfigRepository,
    private val secrets: SecretStore,
    private val profiles: ProfileRepository,
    private val activity: com.polyglot.academy.core.repo.ActivityRepository,
    private val network: () -> NetworkState,
    private val providerFactory: (CredentialSource, (ProviderId) -> ProviderConfig) -> List<AiProvider>,
    private val clock: TimeSource,
    private val onDeviceReady: (Map<ProviderId, ProviderConfig>) -> Boolean = { false },
) {
    @kotlin.concurrent.Volatile private var cachedConfigs: Map<ProviderId, ProviderConfig> = emptyMap()
    val credentials = CredentialSource { id -> secrets.get(secretKeyFor(id)) }
    private val providers: Map<ProviderId, AiProvider> by lazy {
        providerFactory(credentials) { id -> cachedConfigs[id] ?: ProviderConfig(id) }.associateBy { it.descriptor.id }
    }
    private val service by lazy { AiService(providers) }

    suspend fun hasKey(id: ProviderId) = !secrets.get(secretKeyFor(id)).isNullOrBlank()
    /** A key was saved but this device can no longer decrypt it (its key store was reset); the learner must enter it again. */
    suspend fun keyUnreadable(id: ProviderId) = secrets.read(secretKeyFor(id)) is com.polyglot.academy.core.repo.SecretRead.Unreadable

    suspend fun saveKey(id: ProviderId, key: String) {
        val clean = com.polyglot.academy.core.ai.ApiKeyText.clean(key)
        if (clean.isEmpty()) secrets.remove(secretKeyFor(id)) else secrets.put(secretKeyFor(id), clean)
        // A new key invalidates the previous verification.
        configs.update(id) { it.copy(lastTest = ConnectionStatus.NEVER_TESTED, lastErrorMessage = null) }
    }

    suspend fun saveConfig(config: ProviderConfig) = configs.save(config)

    /** [capability] selects a per-feature provider choice when the learner made one. */
    suspend fun routingContext(perItemCloudConsent: Boolean = false, capability: AiCapability? = null): RoutingContext {
        val cfg = configs.current()
        cachedConfigs = cfg
        val present = ProviderCatalog.all.filter { d -> !d.requiresApiKey || hasKey(d.id) }.map { it.id }.toSet()
        val settings = profiles.currentSettings()
        val preferred = capability?.let { settings.aiFeatureProviders[it] } ?: configs.preferredProvider.first()
        val preference = capability?.let { settings.aiRoutePreferences[it] } ?: com.polyglot.academy.core.ai.RoutePreference.AS_CHOSEN
        return RoutingContext(settings.privacy, network(), preferred, cfg, present, onDeviceReady(cfg), perItemCloudConsent, preference)
    }

    /** Sets where one feature's requests go first (REC-015); AS_CHOSEN clears it. */
    suspend fun setRoutePreference(capability: AiCapability, preference: com.polyglot.academy.core.ai.RoutePreference) = profiles.updateSettings { s ->
        s.copy(aiRoutePreferences = if (preference == com.polyglot.academy.core.ai.RoutePreference.AS_CHOSEN) s.aiRoutePreferences - capability
            else s.aiRoutePreferences + (capability to preference))
    }

    suspend fun route(capability: AiCapability, categories: Set<DataCategory>): RouteDecision =
        ProviderRouter.route(capability, categories, routingContext(capability = capability))

    /** Sets (or with null clears) the provider used for one feature. */
    suspend fun setFeatureProvider(capability: AiCapability, id: ProviderId?) = profiles.updateSettings { s ->
        s.copy(aiFeatureProviders = if (id == null) s.aiFeatureProviders - capability else s.aiFeatureProviders + (capability to id))
    }

    /** Models available to the learner's key, loaded from the provider (null = no listing API). */
    suspend fun listModels(id: ProviderId): Result<List<String>?> = runCatching {
        cachedConfigs = configs.current()
        (providers[id] ?: throw com.polyglot.academy.core.ai.AiError.NotConfigured(id)).listModels()
    }

    /** Near the daily limit, requests run one at a time so several cannot pass the check together (BUG-11). */
    private val nearLimit = kotlinx.coroutines.sync.Mutex()

    suspend fun execute(capability: AiCapability, request: ChatRequest, perItemCloudConsent: Boolean = false): AiOutcome =
        if (budgetStatus().tokensWarning) nearLimit.withLock { executeOnce(capability, request, perItemCloudConsent) }
        else executeOnce(capability, request, perItemCloudConsent)

    private suspend fun executeOnce(capability: AiCapability, request: ChatRequest, perItemCloudConsent: Boolean): AiOutcome {
        val ctx = routingContext(perItemCloudConsent, capability)
        val budget = budgetStatus()
        // Past the learner's daily limit, cloud providers are left out; a local server or on-device model may still answer.
        val effective = if (!budget.tokensReached) ctx else ctx.copy(configs = ctx.configs.mapValues { (id, c) ->
            if (ProviderCatalog.of(id).location == ProviderLocation.CLOUD) c.copy(enabled = false) else c
        })
        val outcome = service.execute(capability, request, effective)
        if (outcome is AiOutcome.Success) {
            configs.update(outcome.response.providerId) { c -> c.copy(requestCount = c.requestCount + 1,
                approxTokensUsed = c.approxTokensUsed + (outcome.response.inputTokens ?: 0) + (outcome.response.outputTokens ?: 0)) }
            if (ProviderCatalog.of(outcome.response.providerId).location == ProviderLocation.CLOUD) {
                val (tokens, estimated) = CloudBudgets.tokensOf(outcome.response, request)
                activity.updateCloudDay(today(), CloudBudgets.KEEP_DAYS) { CloudBudgets.addRequest(it, tokens, estimated) }
            }
        }
        if (outcome is AiOutcome.Failure && budget.tokensReached && outcome.attempts.isEmpty() && outcome.error is com.polyglot.academy.core.ai.AiError.NoProviderAvailable)
            return AiOutcome.Failure(com.polyglot.academy.core.ai.AiError.DailyLimitReached(budget.tokenLimit ?: 0), emptyList())
        return outcome
    }

    private fun today(): String = clock.nowMillis().toLocalDate().toString()

    /** Today's cloud use against the learner's limits. */
    suspend fun budgetStatus(): BudgetStatus = CloudBudgets.status(profiles.currentSettings().cloudBudget, activity.cloudDay(today()))

    /** Days of cloud use, kept in their own table (ARC-02). */
    val budgetDays: kotlinx.coroutines.flow.Flow<Map<String, com.polyglot.academy.core.ai.CloudDay>> get() = activity.cloudDays

    /** Sets the daily limits; null removes a limit. */
    suspend fun setLimits(tokens: Long?, voiceMinutes: Int?) = profiles.updateSettings {
        it.copy(cloudBudget = it.cloudBudget.copy(dailyTokenLimit = tokens?.takeIf { t -> t > 0 }, dailyVoiceMinutes = voiceMinutes?.takeIf { m -> m > 0 }))
    }

    /** Adds the length of a live voice call to today's use. */
    suspend fun recordVoice(seconds: Long) { if (seconds > 0) activity.updateCloudDay(today(), CloudBudgets.KEEP_DAYS) { CloudBudgets.addVoice(it, seconds) } }

    /** Runs a real request; the provider is only marked VERIFIED when it actually answered. */
    suspend fun testConnection(id: ProviderId): ConnectionTestResult {
        cachedConfigs = configs.current()
        val provider = providers[id] ?: return ConnectionTestResult(false, null, com.polyglot.academy.core.ai.AiError.NotConfigured(id), null)
        val result = provider.testConnection()
        configs.update(id) { cfg -> cfg.copy(
            lastTest = if (result.ok) ConnectionStatus.VERIFIED else ConnectionStatus.FAILED,
            lastTestedAtMillis = clock.nowMillis(),
            lastErrorMessage = result.error?.message?.let(SecretRedactor::redact),
        ) }
        return result
    }
}
