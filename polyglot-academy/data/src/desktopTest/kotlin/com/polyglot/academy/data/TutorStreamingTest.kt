package com.polyglot.academy.data

import com.polyglot.academy.core.ai.AiProvider
import com.polyglot.academy.core.ai.ChatRequest
import com.polyglot.academy.core.ai.ChatResponse
import com.polyglot.academy.core.ai.ConnectionTestResult
import com.polyglot.academy.core.ai.ProviderCatalog
import com.polyglot.academy.core.ai.ProviderConfig
import com.polyglot.academy.core.ai.ProviderId
import com.polyglot.academy.core.model.LanguageCode
import com.polyglot.academy.core.model.PrivacyConsent
import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.tutor.TutorRoster
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** ARC-14: the conversation shows the tutor's reply while it is being written, then the finished turn in its place. */
class TutorStreamingTest {
    private class Writer(val rest: CompletableDeferred<Unit>) : AiProvider {
        override val descriptor = ProviderCatalog.OPENAI
        override suspend fun complete(request: ChatRequest): ChatResponse {
            request.onPartial?.invoke("""{"reply": "Good even""")
            rest.await()
            return ChatResponse("""{"reply": "Good evening!", "corrections": [], "vocabulary": ["evening"]}""", descriptor.id, "m", 1, 1)
        }
        override suspend fun testConnection() = ConnectionTestResult(true, 1, null, "m")
    }

    @Test fun theStartOfTheReplyShowsBeforeItIsFinished() = runBlocking<Unit> {
        val clock = FixedTimeSource(1_761_300_000_000L); val rest = CompletableDeferred<Unit>()
        val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
        val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator(), providerFactory = { _, _ -> listOf(Writer(rest)) })
        store.updateSettings { it.copy(privacy = it.privacy.copy(cloudAiEnabled = true, consentVersionAccepted = PrivacyConsent.CURRENT_VERSION)) }
        store.save(ProviderConfig(ProviderId.OPENAI, enabled = true)); app.providers.saveKey(ProviderId.OPENAI, "test-key-0000"); store.setPreferred(ProviderId.OPENAI)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val talk = app.conversation(scope, LanguageCode.ENGLISH, TutorRoster.byId("emma")!!, null, false, null, null)
            talk.start()
            val writing = withTimeout(5_000) { talk.state.first { it.partialReply != null } }
            assertEquals("Good even", writing.partialReply); assertEquals(0, writing.turns.size)
            // While the tutor writes the opening it is not the learner's turn, and a message cannot cut in.
            kotlin.test.assertTrue(writing.isBusy, "the screen says it is the learner's turn: ${writing.voice}")
            talk.sendText("too early"); kotlinx.coroutines.delay(100); assertEquals(0, talk.state.value.turns.size)
            rest.complete(Unit)
            val done = withTimeout(5_000) { talk.state.first { it.turns.isNotEmpty() } }
            assertEquals("Good evening!", done.turns.single().text); assertNull(done.partialReply)
            withTimeout(5_000) { talk.state.first { !it.isBusy } }
        } finally { scope.cancel() }
    }
}
