package com.polyglot.academy.data

import com.polyglot.academy.core.ai.AiCapability
import com.polyglot.academy.core.ai.AiError
import com.polyglot.academy.core.ai.AiOutcome
import com.polyglot.academy.core.ai.AiProvider
import com.polyglot.academy.core.ai.ChatMessage
import com.polyglot.academy.core.ai.ChatRequest
import com.polyglot.academy.core.ai.ChatResponse
import com.polyglot.academy.core.ai.ChatRole
import com.polyglot.academy.core.ai.ConnectionTestResult
import com.polyglot.academy.core.ai.ProviderCatalog
import com.polyglot.academy.core.ai.ProviderConfig
import com.polyglot.academy.core.ai.ProviderId
import com.polyglot.academy.core.model.PrivacyConsent
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

/** ARC-06 and ENG-24 (BUG-11): counters and the daily cloud limit hold when requests run at the same time. */
class ProviderConcurrencyTest {
    /** Answers every request after a short wait, as a real provider does; 10 + 5 tokens each. */
    private class SlowProvider : AiProvider {
        override val descriptor = ProviderCatalog.OPENAI
        val answered = AtomicInteger()
        override suspend fun complete(request: ChatRequest): ChatResponse {
            delay(30)
            answered.incrementAndGet()
            return ChatResponse("ok", descriptor.id, "fake", 10, 5)
        }
        override suspend fun testConnection() = ConnectionTestResult(true, 1, null, "fake")
    }

    private val clock = FixedTimeSource(1_761_300_000_000L)
    private val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
    private val provider = SlowProvider()
    private val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator(), providerFactory = { _, _ -> listOf(provider) })
    private val req = ChatRequest("s", listOf(ChatMessage(ChatRole.USER, "hi")), emptySet())

    private suspend fun enableCloud() {
        store.updateSettings { it.copy(privacy = it.privacy.copy(cloudAiEnabled = true, consentVersionAccepted = PrivacyConsent.CURRENT_VERSION)) }
        store.save(ProviderConfig(ProviderId.OPENAI, enabled = true))
        app.providers.saveKey(ProviderId.OPENAI, "test-key-0000")
        store.setPreferred(ProviderId.OPENAI)
    }

    @Test fun twentyRequestsAtOnceCountTwenty() = runBlocking<Unit> {
        enableCloud()
        val outcomes = (1..20).map { async(Dispatchers.Default) { app.providers.execute(AiCapability.CHAT, req) } }.awaitAll()
        assertEquals(20, outcomes.count { it is AiOutcome.Success })
        val cfg = store.current().getValue(ProviderId.OPENAI)
        assertEquals(20, cfg.requestCount)
        assertEquals(300, cfg.approxTokensUsed)
    }

    @Test fun nearTheDailyLimitParallelRequestsCannotAllPassIt() = runBlocking<Unit> {
        enableCloud()
        app.providers.setLimits(tokens = 100, voiceMinutes = null)
        repeat(6) { assertEquals(true, app.providers.execute(AiCapability.CHAT, req) is AiOutcome.Success) } // 90 of 100 tokens used
        val outcomes = (1..5).map { async(Dispatchers.Default) { app.providers.execute(AiCapability.CHAT, req) } }.awaitAll()
        assertEquals(1, outcomes.count { it is AiOutcome.Success }, "only one request may start once the limit is close")
        assertEquals(4, outcomes.count { (it as? AiOutcome.Failure)?.error is AiError.DailyLimitReached })
        assertEquals(7, provider.answered.get())
    }
}
