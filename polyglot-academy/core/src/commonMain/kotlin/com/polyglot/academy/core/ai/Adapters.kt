package com.polyglot.academy.core.ai

import com.polyglot.academy.core.model.ProviderLocation
import io.ktor.client.HttpClient
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.addJsonObject

/** Settings an adapter needs at call time. */
fun interface ConfigSource {
    fun config(provider: ProviderId): ProviderConfig
}

private suspend fun timed(block: suspend () -> ChatResponse, now: () -> Long): Pair<ChatResponse, Long> {
    val start = now(); val r = block(); return r to (now() - start)
}

abstract class BaseHttpProvider(
    protected val client: HttpClient,
    protected val credentials: CredentialSource,
    protected val configs: ConfigSource,
    private val clock: () -> Long,
) : AiProvider {
    protected val config: ProviderConfig get() = configs.config(descriptor.id)
    protected val model: String get() = config.model?.takeIf { it.isNotBlank() } ?: descriptor.defaultModel
    // A saved address that is not a web address (a key typed into the wrong field, say) is never used:
    // the provider's own address is, or the provider counts as not set up.
    // A cloud provider is reached only over HTTPS, so the key is never sent in clear text (ENG-16).
    protected open val baseUrl: String
        get() = (config.baseUrl?.takeIf { it.isNotBlank() && (ProviderUrl.isWebAddress(it) || descriptor.id == ProviderId.LOCAL_SERVER) }
            ?: descriptor.defaultBaseUrl ?: throw AiError.NotConfigured(descriptor.id)).trimEnd('/')
            .also { if (descriptor.location == ProviderLocation.CLOUD && !it.startsWith("https://", ignoreCase = true)) throw AiError.NotConfigured(descriptor.id) }

    /** Model ids from the provider's model-list endpoint (sorted, without duplicates). */
    protected fun ids(json: kotlinx.serialization.json.JsonElement?, field: String = "id"): List<String> =
        (json as? JsonArray).orEmpty().mapNotNull { it.path(field).str() }.distinct().sorted()

    protected suspend fun requireKey(): String {
        val key = ApiKeyText.clean(credentials.apiKey(descriptor.id).orEmpty()).ifEmpty { throw AiError.NotConfigured(descriptor.id) }
        // A header can carry only plain ASCII; anything else would fail inside the HTTP client as a "network" error.
        if (!ApiKeyText.isSendable(key)) throw AiError.Authentication(descriptor.id)
        return key
    }

    override suspend fun testConnection(): ConnectionTestResult = try {
        val (r, ms) = timed({
            complete(ChatRequest(system = "Reply with the single word: ok", messages = listOf(ChatMessage(ChatRole.USER, "ping")),
                dataCategories = emptySet(), maxOutputTokens = 16, temperature = 0.0, timeoutMillis = 20_000))
        }, clock)
        ConnectionTestResult(ok = true, latencyMillis = ms, error = null, model = r.model)
    } catch (e: AiError) {
        ConnectionTestResult(ok = false, latencyMillis = null, error = e, model = null)
    }
}

/** OpenAI Chat Completions format; also used by DeepSeek and local OpenAI-compatible servers. */
open class OpenAiCompatibleProvider(
    override val descriptor: ProviderDescriptor,
    client: HttpClient,
    credentials: CredentialSource,
    configs: ConfigSource,
    clock: () -> Long,
) : BaseHttpProvider(client, credentials, configs, clock) {

    // A local server's address is accepted as people type it ("http://computer:11434").
    override val baseUrl: String
        get() = super.baseUrl.let { if (descriptor.id == ProviderId.LOCAL_SERVER) LocalServerUrl.normalize(it) else it }

    protected open suspend fun endpointAndHeaders(): Pair<String, Map<String, String>> {
        val headers = if (descriptor.requiresApiKey) mapOf("Authorization" to "Bearer ${requireKey()}")
        else credentials.apiKey(descriptor.id)?.takeIf { it.isNotBlank() }?.let { mapOf("Authorization" to "Bearer $it") } ?: emptyMap()
        return "$baseUrl/chat/completions" to headers
    }

    protected open fun includeModelInBody() = true

    /**
     * OpenAI's newer models take `max_completion_tokens` (and reasoning models such as gpt-5 and
     * the o-series accept only the default temperature); other compatible services use `max_tokens`.
     */
    private val usesOpenAiParameters get() = descriptor.id == ProviderId.OPENAI || descriptor.id == ProviderId.AZURE_OPENAI
    private fun isReasoningModel(m: String) = m.lowercase().let { it.startsWith("gpt-5") || Regex("^o\\d").containsMatchIn(it) }

    override suspend fun listModels(): List<String>? {
        if (descriptor.id == ProviderId.AZURE_OPENAI) return null
        val (_, headers) = endpointAndHeaders()
        return try {
            ids(getJson(client, descriptor.id, "$baseUrl/models", headers, 20_000)["data"])
        } catch (e: AiError.InvalidResponse) {
            // Older Ollama versions have no OpenAI model list; their own API lists the pulled models.
            if (descriptor.id != ProviderId.LOCAL_SERVER || "404" !in e.message.orEmpty()) throw e
            runCatching { ids(getJson(client, descriptor.id, "${LocalServerUrl.root(baseUrl)}/api/tags", headers, 20_000)["models"], "name") }.getOrElse { throw e }
        }
    }

    override suspend fun complete(request: ChatRequest): ChatResponse {
        val (url, headers) = endpointAndHeaders()
        if (descriptor.id == ProviderId.CUSTOM_OPENAI && model.isBlank()) throw AiError.NotConfigured(descriptor.id)
        val body = buildJsonObject {
            if (includeModelInBody()) put("model", model)
            // Reasoning models think inside this limit; they get room for it on top of the answer.
            val limit = request.maxOutputTokens + ReasoningModels.extraTokens(model)
            if (usesOpenAiParameters) put("max_completion_tokens", limit) else put("max_tokens", limit)
            if (!(usesOpenAiParameters && isReasoningModel(model))) put("temperature", request.temperature)
            if (request.expectJson) putJsonObject("response_format") { put("type", "json_object") }
            if (request.onPartial != null) {
                put("stream", true)
                // Asked only where it is documented; elsewhere the daily limit counts an estimate from the text.
                if (descriptor.id == ProviderId.OPENAI || descriptor.id == ProviderId.DEEPSEEK) putJsonObject("stream_options") { put("include_usage", true) }
            }
            putJsonArray("messages") {
                addJsonObject { put("role", "system"); put("content", request.system) }
                request.messages.forEach { m ->
                    addJsonObject {
                        put("role", if (m.role == ChatRole.USER) "user" else "assistant")
                        if (m.images.isEmpty()) put("content", m.content)
                        else putJsonArray("content") {
                            addJsonObject { put("type", "text"); put("text", m.content) }
                            m.images.forEach { img ->
                                addJsonObject { put("type", "image_url"); putJsonObject("image_url") { put("url", "data:${img.mimeType};base64,${img.base64}") } }
                            }
                        }
                    }
                }
            }
        }
        val json = if (request.onPartial == null) postJson(client, descriptor.id, url, headers, body, request.timeoutMillis)
        else streamed(url, headers, body, request)
        val choice = json.path("choices", 0)
        if (choice.path("finish_reason").str() == "content_filter") throw AiError.ContentFiltered(descriptor.id)
        val text = choice.path("message", "content").str()?.takeIf { it.isNotEmpty() || choice.path("finish_reason").str() != "length" }
            ?: throw AiError.InvalidResponse(descriptor.id,
                if (choice.path("finish_reason").str() == "length") "the answer was cut off before any text (length)" else "missing choices[0].message.content")
        return ChatResponse(text, descriptor.id, json.path("model").str() ?: model,
            json.path("usage", "prompt_tokens").int(), json.path("usage", "completion_tokens").int())
    }

    /** The streamed pieces put together in the shape of an ordinary answer, so both are checked in the same way. */
    private suspend fun streamed(url: String, headers: Map<String, String>, body: JsonObject, request: ChatRequest): JsonObject {
        val text = StringBuilder(); var finish: String? = null; var name: String? = null; var usage: JsonObject? = null
        postEvents(client, descriptor.id, url, headers, body, request.timeoutMillis) { e ->
            e.path("model").str()?.let { name = it }
            (e["usage"] as? JsonObject)?.let { usage = it }
            val choice = e.path("choices", 0)
            choice.path("finish_reason").str()?.let { finish = it }
            choice.path("delta", "content").str()?.takeIf { it.isNotEmpty() }?.let { text.append(it); request.onPartial?.invoke(text.toString()) }
        }?.let { return it }
        return buildJsonObject {
            name?.let { put("model", it) }; usage?.let { put("usage", it) }
            putJsonArray("choices") { addJsonObject {
                finish?.let { put("finish_reason", it) }
                if (text.isNotEmpty()) putJsonObject("message") { put("content", text.toString()) }
            } }
        }
    }
}

class AzureOpenAiProvider(
    client: HttpClient, credentials: CredentialSource, configs: ConfigSource, clock: () -> Long,
) : OpenAiCompatibleProvider(ProviderCatalog.AZURE_OPENAI, client, credentials, configs, clock) {
    override suspend fun endpointAndHeaders(): Pair<String, Map<String, String>> {
        val deployment = config.deployment?.takeIf { it.isNotBlank() } ?: throw AiError.NotConfigured(descriptor.id)
        return "$baseUrl/openai/deployments/$deployment/chat/completions?api-version=$API_VERSION" to mapOf("api-key" to requireKey())
    }
    override fun includeModelInBody() = false
    companion object { const val API_VERSION = "2024-10-21" }
}

class AnthropicProvider(
    client: HttpClient, credentials: CredentialSource, configs: ConfigSource, clock: () -> Long,
) : BaseHttpProvider(client, credentials, configs, clock) {
    override val descriptor = ProviderCatalog.ANTHROPIC

    private suspend fun headers() = mapOf("x-api-key" to requireKey(), "anthropic-version" to "2023-06-01")

    override suspend fun listModels(): List<String> = ids(getJson(client, descriptor.id, "$baseUrl/models?limit=100", headers(), 20_000)["data"])

    override suspend fun complete(request: ChatRequest): ChatResponse {
        val body = buildJsonObject {
            put("model", model)
            put("max_tokens", request.maxOutputTokens)
            put("temperature", request.temperature)
            put("system", request.system)
            if (request.onPartial != null) put("stream", true)
            putJsonArray("messages") {
                request.messages.forEach { m ->
                    addJsonObject {
                        put("role", if (m.role == ChatRole.USER) "user" else "assistant")
                        if (m.images.isEmpty()) put("content", m.content)
                        else putJsonArray("content") {
                            m.images.forEach { img ->
                                addJsonObject {
                                    put("type", "image")
                                    putJsonObject("source") { put("type", "base64"); put("media_type", img.mimeType); put("data", img.base64) }
                                }
                            }
                            addJsonObject { put("type", "text"); put("text", m.content) }
                        }
                    }
                }
            }
        }
        val json = if (request.onPartial == null) postJson(client, descriptor.id, "$baseUrl/messages", headers(), body, request.timeoutMillis) else streamed(body, request)
        val content = json["content"] as? JsonArray ?: throw AiError.InvalidResponse(descriptor.id, "missing content")
        if (json.path("stop_reason").str() == "refusal") throw AiError.ContentFiltered(descriptor.id)
        val text = content.mapNotNull { block -> if (block.path("type").str() == "text") block.path("text").str() else null }.joinToString("")
        if (text.isEmpty()) throw AiError.InvalidResponse(descriptor.id, "no text blocks")
        return ChatResponse(text, descriptor.id, json.path("model").str() ?: model,
            json.path("usage", "input_tokens").int(), json.path("usage", "output_tokens").int())
    }

    private suspend fun streamed(body: JsonObject, request: ChatRequest): JsonObject {
        val text = StringBuilder(); var stop: String? = null; var name: String? = null; var input: Int? = null; var output: Int? = null
        postEvents(client, descriptor.id, "$baseUrl/messages", headers(), body, request.timeoutMillis) { e ->
            when (e.path("type").str()) {
                "message_start" -> { name = e.path("message", "model").str(); input = e.path("message", "usage", "input_tokens").int() }
                "content_block_delta" -> e.path("delta", "text").str()?.let { text.append(it); request.onPartial?.invoke(text.toString()) }
                "message_delta" -> { e.path("delta", "stop_reason").str()?.let { stop = it }; e.path("usage", "output_tokens").int()?.let { output = it } }
            }
        }?.let { return it }
        return buildJsonObject {
            name?.let { put("model", it) }; stop?.let { put("stop_reason", it) }
            putJsonArray("content") { if (text.isNotEmpty()) addJsonObject { put("type", "text"); put("text", text.toString()) } }
            putJsonObject("usage") { input?.let { put("input_tokens", it) }; output?.let { put("output_tokens", it) } }
        }
    }
}

class GeminiProvider(
    client: HttpClient, credentials: CredentialSource, configs: ConfigSource, clock: () -> Long,
) : BaseHttpProvider(client, credentials, configs, clock) {
    override val descriptor = ProviderCatalog.GEMINI

    /** Only models that support generateContent, without the "models/" prefix. */
    override suspend fun listModels(): List<String> {
        val json = getJson(client, descriptor.id, "$baseUrl/models?pageSize=200", mapOf("x-goog-api-key" to requireKey()), 20_000)
        return (json["models"] as? JsonArray).orEmpty().filter { m ->
            (m.path("supportedGenerationMethods") as? JsonArray).orEmpty().any { it.str() == "generateContent" }
        }.mapNotNull { it.path("name").str()?.removePrefix("models/") }
            .filterNot { n -> listOf("tts", "image", "embedding", "audio", "live", "aqa").any { it in n } }.distinct().sorted()
    }

    override suspend fun complete(request: ChatRequest): ChatResponse {
        val body = buildJsonObject {
            putJsonObject("systemInstruction") { putJsonArray("parts") { addJsonObject { put("text", request.system) } } }
            put("contents", buildJsonArray {
                request.messages.forEach { m ->
                    addJsonObject {
                        put("role", if (m.role == ChatRole.USER) "user" else "model")
                        putJsonArray("parts") {
                            m.images.forEach { img ->
                                addJsonObject { putJsonObject("inlineData") { put("mimeType", img.mimeType); put("data", img.base64) } }
                            }
                            addJsonObject { put("text", m.content) }
                        }
                    }
                }
            })
            putJsonObject("generationConfig") {
                // Gemini 2.5+ "thinks" first, and the thinking counts against maxOutputTokens: with a small
                // limit (the connection test asks for 16) nothing is left for the answer. Flash models can turn
                // it off; Pro and Gemini 3 cannot, so they get room for it on top of the answer.
                val thinking = GeminiThinking.of(model)
                put("maxOutputTokens", request.maxOutputTokens + thinking.extraTokens)
                put("temperature", request.temperature)
                if (request.expectJson) put("responseMimeType", "application/json")
                thinking.config?.let { put("thinkingConfig", it) }
            }
        }
        val headers = mapOf("x-goog-api-key" to requireKey())
        val json = if (request.onPartial == null) postJson(client, descriptor.id, "$baseUrl/models/$model:generateContent", headers, body, request.timeoutMillis)
        else streamed(headers, body, request)
        if (json.path("promptFeedback", "blockReason") != null) throw AiError.ContentFiltered(descriptor.id)
        val candidate = json.path("candidates", 0)
        if (candidate.path("finishReason").str() == "SAFETY") throw AiError.ContentFiltered(descriptor.id)
        val parts = candidate.path("content", "parts") as? JsonArray ?: throw AiError.InvalidResponse(descriptor.id,
            if (candidate.path("finishReason").str() == "MAX_TOKENS") "the answer was cut off before any text (MAX_TOKENS)" else "missing candidates[0].content.parts")
        val text = parts.mapNotNull { it.path("text").str() }.joinToString("")
        if (text.isEmpty()) throw AiError.InvalidResponse(descriptor.id, "empty text")
        return ChatResponse(text, descriptor.id, json.path("modelVersion").str() ?: model,
            json.path("usageMetadata", "promptTokenCount").int(), json.path("usageMetadata", "candidatesTokenCount").int())
    }

    private suspend fun streamed(headers: Map<String, String>, body: JsonObject, request: ChatRequest): JsonObject {
        val text = StringBuilder(); var last: JsonObject? = null; var finish: String? = null; var blocked: kotlinx.serialization.json.JsonElement? = null
        postEvents(client, descriptor.id, "$baseUrl/models/$model:streamGenerateContent?alt=sse", headers, body, request.timeoutMillis) { e ->
            last = e
            e.path("promptFeedback")?.let { blocked = it }
            e.path("candidates", 0, "finishReason").str()?.let { finish = it }
            val more = (e.path("candidates", 0, "content", "parts") as? JsonArray).orEmpty().mapNotNull { it.path("text").str() }.joinToString("")
            if (more.isNotEmpty()) { text.append(more); request.onPartial?.invoke(text.toString()) }
        }?.let { return it }
        return buildJsonObject {
            last?.get("modelVersion")?.let { put("modelVersion", it) }; last?.get("usageMetadata")?.let { put("usageMetadata", it) }
            blocked?.let { put("promptFeedback", it) }
            putJsonArray("candidates") { addJsonObject {
                finish?.let { put("finishReason", it) }
                if (text.isNotEmpty()) putJsonObject("content") { putJsonArray("parts") { addJsonObject { put("text", text.toString()) } } }
            } }
        }
    }
}

/** How to ask a Gemini model for a short answer, by model name (unknown models get no thinking settings). */
internal class GeminiThinking(val config: JsonObject?, val extraTokens: Int) {
    companion object {
        fun of(model: String): GeminiThinking {
            val m = model.lowercase()
            return when {
                m.startsWith("gemini-2.5") && "pro" !in m -> GeminiThinking(buildJsonObject { put("thinkingBudget", 0) }, 0)
                m.startsWith("gemini-2.5") -> GeminiThinking(buildJsonObject { put("thinkingBudget", 128) }, 512)
                m.startsWith("gemini-3") -> GeminiThinking(buildJsonObject { put("thinkingLevel", "low") }, 2048)
                else -> GeminiThinking(null, 0)
            }
        }
    }
}

/** Factory for every HTTP-based provider. */
fun createHttpProviders(
    client: HttpClient,
    credentials: CredentialSource,
    configs: ConfigSource,
    clock: () -> Long,
): List<AiProvider> = listOf(
    OpenAiCompatibleProvider(ProviderCatalog.OPENAI, client, credentials, configs, clock),
    AzureOpenAiProvider(client, credentials, configs, clock),
    GeminiProvider(client, credentials, configs, clock),
    AnthropicProvider(client, credentials, configs, clock),
    OpenAiCompatibleProvider(ProviderCatalog.DEEPSEEK, client, credentials, configs, clock),
    OpenAiCompatibleProvider(ProviderCatalog.MISTRAL, client, credentials, configs, clock),
    OpenAiCompatibleProvider(ProviderCatalog.GROQ, client, credentials, configs, clock),
    OpenAiCompatibleProvider(ProviderCatalog.XAI, client, credentials, configs, clock),
    OpenAiCompatibleProvider(ProviderCatalog.OPENROUTER, client, credentials, configs, clock),
    OpenAiCompatibleProvider(ProviderCatalog.QWEN, client, credentials, configs, clock),
    OpenAiCompatibleProvider(ProviderCatalog.CUSTOM_OPENAI, client, credentials, configs, clock),
    OpenAiCompatibleProvider(ProviderCatalog.LOCAL_SERVER, client, credentials, configs, clock),
)
