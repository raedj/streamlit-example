package com.polyglot.academy.core

import com.polyglot.academy.core.ai.AiError
import com.polyglot.academy.core.ai.AiProvider
import com.polyglot.academy.core.ai.AnthropicProvider
import com.polyglot.academy.core.ai.ChatMessage
import com.polyglot.academy.core.ai.ChatRequest
import com.polyglot.academy.core.ai.ChatRole
import com.polyglot.academy.core.ai.ConfigSource
import com.polyglot.academy.core.ai.CredentialSource
import com.polyglot.academy.core.ai.GeminiProvider
import com.polyglot.academy.core.ai.OpenAiCompatibleProvider
import com.polyglot.academy.core.ai.ProviderCatalog
import com.polyglot.academy.core.ai.ProviderConfig
import com.polyglot.academy.core.tutor.TutorResponseParser
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ARC-14: answers shown as they are written. */
class StreamingTest {
    private val keys = CredentialSource { "test-key-123" }
    private val configs = ConfigSource { ProviderConfig(it, enabled = true) }
    private var url = ""; private var body = ""

    private fun client(answer: String, type: String = "text/event-stream", status: HttpStatusCode = HttpStatusCode.OK) = HttpClient(MockEngine { r ->
        url = r.url.toString(); body = (r.body as TextContent).text
        respond(answer, status, headersOf(HttpHeaders.ContentType, type))
    })

    private suspend fun ask(p: AiProvider) = mutableListOf<String>().let { parts ->
        p.complete(ChatRequest("s", listOf(ChatMessage(ChatRole.USER, "hi")), emptySet(), onPartial = { parts += it })) to parts
    }
    private fun openAi(c: HttpClient) = OpenAiCompatibleProvider(ProviderCatalog.OPENAI, c, keys, configs, { 0L })
    private fun real(block: suspend () -> Unit) = runTest { withContext(Dispatchers.Default) { block() } }

    @Test fun openAiFormat() = real {
        val (r, parts) = ask(openAi(client(": keep-alive\n\ndata: {\"model\":\"m1\",\"choices\":[{\"delta\":{\"role\":\"assistant\",\"content\":\"\"}}]}\n\n" +
            "data: {\"choices\":[{\"delta\":{\"content\":\"Hel\"}}]}\r\n\r\ndata: {\"choices\":[{\"delta\":{\"content\":\"lo\"},\"finish_reason\":\"stop\"}]}\n\n" +
            "data: {\"choices\":[],\"usage\":{\"prompt_tokens\":7,\"completion_tokens\":2}}\n\ndata: [DONE]\n\n")))
        assertEquals("Hello", r.text); assertEquals(listOf("Hel", "Hello"), parts)
        assertEquals("m1", r.model); assertEquals(7, r.inputTokens); assertEquals(2, r.outputTokens)
        assertTrue("\"stream\":true" in body && "\"include_usage\":true" in body, body)
    }

    @Test fun anthropicFormat() = real {
        val (r, parts) = ask(AnthropicProvider(client("event: message_start\ndata: {\"type\":\"message_start\",\"message\":{\"model\":\"c1\",\"usage\":{\"input_tokens\":5,\"output_tokens\":1}}}\n\n" +
            "event: ping\ndata: {\"type\":\"ping\"}\n\nevent: content_block_delta\ndata: {\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"text_delta\",\"text\":\"Bon\"}}\n\n" +
            "event: content_block_delta\ndata: {\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"text_delta\",\"text\":\"jour\"}}\n\n" +
            "event: message_delta\ndata: {\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"end_turn\"},\"usage\":{\"output_tokens\":9}}\n\nevent: message_stop\ndata: {\"type\":\"message_stop\"}\n\n"), keys, configs, { 0L }))
        assertEquals("Bonjour", r.text); assertEquals(listOf("Bon", "Bonjour"), parts)
        assertEquals("c1", r.model); assertEquals(5, r.inputTokens); assertEquals(9, r.outputTokens)
    }

    @Test fun geminiFormat() = real {
        val (r, parts) = ask(GeminiProvider(client("data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"你\"}]}}]}\n\n" +
            "data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"好\"}]},\"finishReason\":\"STOP\"}],\"modelVersion\":\"g1\",\"usageMetadata\":{\"promptTokenCount\":3,\"candidatesTokenCount\":2}}\n\n"), keys, configs, { 0L }))
        assertEquals("你好", r.text); assertEquals(listOf("你", "你好"), parts)
        assertEquals("g1", r.model); assertEquals(3, r.inputTokens); assertEquals(2, r.outputTokens)
        assertTrue(":streamGenerateContent?alt=sse" in url && "key=" !in url, url)
    }

    @Test fun errorsAreNamedAsBeforeAndAServerThatDoesNotStreamStillWorks() = real {
        assertFailsWith<AiError.Authentication> { ask(openAi(client("{}", "application/json", HttpStatusCode.Unauthorized))) }
        assertFailsWith<AiError.Server> { ask(openAi(client("data: {\"choices\":[{\"delta\":{\"content\":\"Hal\"}}]}\n\ndata: {\"error\":{\"message\":\"overloaded\",\"code\":503}}\n\n"))) }
        assertFailsWith<AiError.InvalidResponse> { ask(openAi(client("data: [DONE]\n\n"))) }
        val (whole, parts) = ask(openAi(client("""{"choices":[{"message":{"content":"all at once"}}]}""", "application/json")))
        assertEquals("all at once", whole.text); assertEquals(0, parts.size)
    }

    @Test fun onlyTheReplyIsShownFromAnUnfinishedAnswer() {
        val raw = """{"reply": "Say \"hi\"\nمرحبا \ud83d\ude00 \u4f60!", "reply_translation": "secret", "corrections": []}"""
        val full = "Say \"hi\"\nمرحبا \uD83D\uDE00 你!"
        assertEquals(full, TutorResponseParser.parse(raw, "x").reply())
        var last = ""
        for (n in 0..raw.length) {
            val p = TutorResponseParser.partialReply(raw.take(n)) ?: ""
            assertTrue(full.startsWith(p), "cut at $n shows: $p"); assertTrue(p.length >= last.length, "went back at $n"); last = p
        }
        assertEquals(full, last)
        assertNull(TutorResponseParser.partialReply("```json\n{ \"re"))
        assertEquals("Plain words", TutorResponseParser.partialReply("Plain words"))
    }
    private fun com.polyglot.academy.core.tutor.TutorReply.reply() = text
}
