package com.polyglot.academy.core

import com.polyglot.academy.core.ai.AiError
import com.polyglot.academy.core.ai.AnthropicProvider
import com.polyglot.academy.core.ai.ChatMessage
import com.polyglot.academy.core.ai.ChatRequest
import com.polyglot.academy.core.ai.ChatRole
import com.polyglot.academy.core.ai.ConfigSource
import com.polyglot.academy.core.ai.CredentialSource
import com.polyglot.academy.core.ai.ErrorReport
import com.polyglot.academy.core.ai.GeminiProvider
import com.polyglot.academy.core.ai.OpenAiCompatibleProvider
import com.polyglot.academy.core.ai.ProviderCatalog
import com.polyglot.academy.core.ai.ProviderConfig
import com.polyglot.academy.core.ai.ProviderId
import com.polyglot.academy.core.ai.SecretRedactor
import com.polyglot.academy.core.localai.LocalModelCatalog
import com.polyglot.academy.core.localai.SpeechModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** ENG-16 (HTTPS for every cloud provider, one redactor) and ENG-17 (model links pinned to a commit). */
class SecurityHardeningTest {
    private val keys = CredentialSource { "test-key-123" }
    private val req = ChatRequest("Be a tutor", listOf(ChatMessage(ChatRole.USER, "Hello")), emptySet())
    private var requests = 0
    private val client = HttpClient(MockEngine {
        requests++
        respond("""{"choices":[{"message":{"content":"ok"}}]}""", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    })
    private fun at(id: ProviderId, url: String) = ConfigSource { ProviderConfig(id, enabled = true, baseUrl = url) }

    @Test fun cloudProvidersNeverSendTheKeyOverPlainHttp() = runTest { withContext(Dispatchers.Default) {
        val plain = "http://api.example.com/v1"
        assertFailsWith<AiError.NotConfigured> { OpenAiCompatibleProvider(ProviderCatalog.MISTRAL, client, keys, at(ProviderId.MISTRAL, plain), { 0L }).complete(req) }
        assertFailsWith<AiError.NotConfigured> { OpenAiCompatibleProvider(ProviderCatalog.OPENAI, client, keys, at(ProviderId.OPENAI, plain), { 0L }).complete(req) }
        assertFailsWith<AiError.NotConfigured> { AnthropicProvider(client, keys, at(ProviderId.ANTHROPIC, plain), { 0L }).complete(req) }
        assertFailsWith<AiError.NotConfigured> { GeminiProvider(client, keys, at(ProviderId.GEMINI, plain), { 0L }).complete(req) }
        assertEquals(0, requests, "nothing may be sent to a plain-http cloud address")
        // A server on the learner's own network may still use http.
        OpenAiCompatibleProvider(ProviderCatalog.LOCAL_SERVER, client, keys, at(ProviderId.LOCAL_SERVER, "http://192.168.1.5:11434/v1"), { 0L }).complete(req)
        assertEquals(1, requests)
    } }

    private val samples = listOf(
        "callback?token=abcd1234efgh5678",
        "used sk-abcdefgh1 here",
        "Authorization: Bearer abcdefghijklmnop",
        "x-api-key: abcdefgh12345",
        "AIzaSyA1234567890123456789012 rejected",
        "subscription-key=ffeeddccbbaa99887766",
    )
    private val secrets = listOf("abcd1234efgh5678", "sk-abcdefgh1", "abcdefghijklmnop", "abcdefgh12345", "AIzaSyA", "ffeeddccbbaa99887766")

    @Test fun oneRedactorIsUsedEverywhereAndHidesEveryKnownShape() {
        samples.zip(secrets).forEach { (text, secret) ->
            assertEquals(ErrorReport.redact(text), SecretRedactor.redact(text), "both names must give the same result")
            assertFalse(secret in SecretRedactor.redact(text), "left in: $text")
        }
        assertEquals("لم ينجح الاختبار: رُفض المفتاح", SecretRedactor.redact("لم ينجح الاختبار: رُفض المفتاح"))
    }

    private val pinned = Regex("""^https://huggingface\.co/[^/]+/[^/]+/resolve/[0-9a-f]{40}/[^/]+$""")

    @Test fun everyModelLinkIsPinnedToACommit() {
        (LocalModelCatalog.models.map { it.downloadUrl } + SpeechModel.URL).forEach { assertTrue(pinned.matches(it), it) }
    }
}
