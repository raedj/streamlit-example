package com.polyglot.academy.core

import com.polyglot.academy.core.ai.AiError
import com.polyglot.academy.core.ai.ChatMessage
import com.polyglot.academy.core.ai.ChatRequest
import com.polyglot.academy.core.ai.ChatRole
import com.polyglot.academy.core.ai.ConfigSource
import com.polyglot.academy.core.ai.CredentialSource
import com.polyglot.academy.core.ai.OpenAiCompatibleProvider
import com.polyglot.academy.core.ai.ProviderCatalog
import com.polyglot.academy.core.ai.ProviderConfig
import com.polyglot.academy.core.ai.ProviderDescriptor
import com.polyglot.academy.core.ai.defaultHttpClient
import com.polyglot.academy.core.realtime.KtorRealtimeTransport
import com.polyglot.academy.core.sync.SyncError
import com.polyglot.academy.core.sync.WebDavRemote
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.DataInputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * ENG-23: the HTTP engine the app really uses (Ktor over OkHttp), against a server on this computer. The other
 * tests replace the engine, so they cannot see a change in it when Ktor or OkHttp is upgraded.
 */
class RealNetworkEngineTest {
    private val loopback = InetAddress.getByName("127.0.0.1")
    private val client = defaultHttpClient()
    private val pool = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(loopback, 0), 0).apply { executor = pool; start() }
    private val base = "http://127.0.0.1:${server.address.port}"

    @AfterTest fun close() { client.close(); server.stop(0); pool.shutdownNow() }

    private fun chat(d: ProviderDescriptor, url: String, timeout: Long = 10_000) = runBlocking {
        OpenAiCompatibleProvider(d, client, CredentialSource { "test-key-123" }, ConfigSource { ProviderConfig(d.id, enabled = true, baseUrl = url, model = "m") }, { 0L })
            .complete(ChatRequest("Be a tutor", listOf(ChatMessage(ChatRole.USER, "你好، مرحبا")), emptySet(), timeoutMillis = timeout))
    }

    @Test fun aChatRequestKeepsItsBodyHeadersAndUnicode() {
        var body = ""; var auth: String? = null; var type: String? = null
        server.createContext("/v1/chat/completions") { x ->
            body = x.requestBody.readBytes().decodeToString(); auth = x.requestHeaders.getFirst("Authorization"); type = x.requestHeaders.getFirst("Content-Type")
            val r = """{"choices":[{"message":{"content":"很好 — ممتاز"}}]}""".encodeToByteArray()
            x.responseHeaders.add("Content-Type", "application/json"); x.sendResponseHeaders(200, r.size.toLong()); x.responseBody.use { it.write(r) }
        }
        assertEquals("很好 — ممتاز", chat(ProviderCatalog.LOCAL_SERVER, "$base/v1").text)
        assertTrue("你好، مرحبا" in body, body)
        assertEquals("Bearer test-key-123", auth)
        assertTrue(type.orEmpty().startsWith("application/json"), type)
    }

    /** ARC-14: the first words are shown while the server is still writing the rest, and a silent server is given up on. */
    @Test fun aStreamedAnswerArrivesPieceByPiece() {
        val seen = java.util.concurrent.CountDownLatch(1); var early = false
        server.createContext("/v1/chat/completions") { x ->
            x.requestBody.readBytes(); x.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8"); x.sendResponseHeaders(200, 0)
            fun event(s: String) { x.responseBody.write("data: $s\n\n".toByteArray()); x.responseBody.flush() }
            event("""{"choices":[{"delta":{"content":"مر"}}]}""")
            early = seen.await(5, java.util.concurrent.TimeUnit.SECONDS) // the rest is written only after the app has shown the start
            event("""{"choices":[{"delta":{"content":"حبا"},"finish_reason":"stop"}]}"""); event("[DONE]"); x.close()
        }
        server.createContext("/quiet/chat/completions") { x ->
            x.responseHeaders.add("Content-Type", "text/event-stream"); x.sendResponseHeaders(200, 0)
            runCatching { x.responseBody.write(": waiting\n\n".toByteArray()); x.responseBody.flush(); Thread.sleep(3_000) }; x.close()
        }
        val parts = java.util.Collections.synchronizedList(mutableListOf<String>())
        fun ask(url: String, timeout: Long) = runBlocking {
            OpenAiCompatibleProvider(ProviderCatalog.LOCAL_SERVER, client, CredentialSource { null }, ConfigSource { ProviderConfig(it, enabled = true, baseUrl = url, model = "m") }, { 0L })
                .complete(ChatRequest("s", listOf(ChatMessage(ChatRole.USER, "hi")), emptySet(), timeoutMillis = timeout, onPartial = { parts += it; seen.countDown() }))
        }
        assertEquals("مرحبا", ask("$base/v1", 10_000).text)
        assertTrue(early, "the first piece was not delivered before the answer ended")
        assertEquals(listOf("مر", "مرحبا"), parts.toList())
        assertFailsWith<AiError.Timeout> { ask("$base/quiet", 500) }
    }

    /** The provider screen chooses its explanation from the name of the failure (Settings.explain). */
    @Test fun failuresKeepTheNamesTheHelpTextsLookFor() {
        fun detail(d: ProviderDescriptor, url: String, timeout: Long = 10_000) = assertFailsWith<AiError.Network> { chat(d, url, timeout) }.detail
        val closed = ServerSocket(0, 1, loopback).use { it.localPort }
        detail(ProviderCatalog.LOCAL_SERVER, "http://127.0.0.1:$closed/v1").let { assertTrue("ConnectException" in it, it) }
        detail(ProviderCatalog.OPENAI, "https://no-such-host.invalid/v1").let { assertTrue("UnknownHost" in it, it) }
        ServerSocket(0, 1, loopback).use { plain -> // a server that answers a TLS greeting in plain text
            thread(isDaemon = true) { runCatching { plain.accept().use {
                // Read the greeting first: closing with unread data resets the connection, and the reply can be lost.
                it.getInputStream().read(ByteArray(4096))
                it.getOutputStream().write("HTTP/1.1 400 Bad Request\r\n\r\n".toByteArray()); Thread.sleep(500)
            } } }
            detail(ProviderCatalog.OPENAI, "https://127.0.0.1:${plain.localPort}/v1").let { assertTrue("SSL" in it, it) }
        }
        server.createContext("/slow/chat/completions") { x -> runCatching { Thread.sleep(3_000) }; x.close() }
        assertFailsWith<AiError.Timeout> { chat(ProviderCatalog.LOCAL_SERVER, "$base/slow", timeout = 400) }
    }

    @Test fun aRedirectIsNotFollowedWithTheKey() {
        var reached = false
        server.createContext("/moved/chat/completions") { x -> x.responseHeaders.add("Location", "$base/other"); x.sendResponseHeaders(307, -1); x.close() }
        server.createContext("/other") { x -> reached = true; x.sendResponseHeaders(200, -1); x.close() }
        assertFailsWith<AiError> { chat(ProviderCatalog.LOCAL_SERVER, "$base/moved") }
        assertEquals(false, reached, "the key was sent on to another address")
    }

    @Test fun webDavSyncWritesReadsAndNoticesAChange() = runBlocking<Unit> {
        var stored: ByteArray? = null; var version = 0; val methods = mutableListOf<String>()
        server.createContext("/dav") { x ->
            methods += x.requestMethod
            val sent = x.requestBody.readBytes(); val tag = "\"v$version\""
            when (x.requestMethod) {
                "MKCOL" -> x.sendResponseHeaders(201, -1)
                "PUT" -> if (x.requestHeaders.getFirst("If-Match").let { it != null && it != tag }) x.sendResponseHeaders(412, -1)
                    else { stored = sent; version++; x.responseHeaders.add("ETag", "\"v$version\""); x.sendResponseHeaders(204, -1) }
                "GET" -> stored?.let { x.responseHeaders.add("ETag", tag); x.sendResponseHeaders(200, it.size.toLong()); x.responseBody.write(it) } ?: x.sendResponseHeaders(404, -1)
            }
            x.close()
        }
        val remote = WebDavRemote(client, "$base/dav", "u", "p")
        assertNull(remote.read())
        val data = ByteArray(300_000) { (it * 31).toByte() }
        assertEquals("\"v1\"", remote.write(data, null, exists = false))
        remote.read()!!.let { assertContentEquals(data, it.bytes); assertEquals("\"v1\"", it.etag) }
        assertEquals("\"v2\"", remote.write(data, "\"v1\"", exists = true))
        assertFailsWith<SyncError.Changed> { remote.write(data, "\"v1\"", exists = true) }
        assertEquals(listOf("GET", "MKCOL", "PUT", "GET", "PUT", "PUT"), methods)
    }

    @Test fun aLiveVoiceSocketSendsAndReceivesText() = runBlocking<Unit> {
        ServerSocket(0, 1, loopback).use { listener ->
            var auth: String? = null
            // The least a WebSocket server needs: the handshake, then one text frame sent back as it came.
            thread(isDaemon = true) {
                listener.accept().use { s ->
                    val input = DataInputStream(s.getInputStream()); val head = StringBuilder()
                    while (!head.endsWith("\r\n\r\n")) head.append(input.readByte().toInt().toChar())
                    fun h(n: String) = head.lines().firstOrNull { it.startsWith("$n:", ignoreCase = true) }?.substringAfter(':')?.trim()
                    auth = h("Authorization")
                    val accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((h("Sec-WebSocket-Key") + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()))
                    val out = s.getOutputStream()
                    out.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $accept\r\n\r\n".toByteArray())
                    check(input.readUnsignedByte() == 0x81); val n = input.readUnsignedByte() and 0x7F; check(n < 126)
                    val mask = ByteArray(4).also(input::readFully); val text = ByteArray(n).also(input::readFully)
                    for (i in text.indices) text[i] = (text[i].toInt() xor mask[i % 4].toInt()).toByte()
                    out.write(byteArrayOf(0x81.toByte(), n.toByte()) + text); out.flush()
                    runCatching { while (input.read() >= 0) Unit }
                }
            }
            val socket = KtorRealtimeTransport(client).connect("ws://127.0.0.1:${listener.localPort}/v1/realtime", mapOf("Authorization" to "Bearer test-key-123"))
            socket.send("""{"type":"مرحبا"}""")
            assertEquals("""{"type":"مرحبا"}""", withTimeout(5_000) { socket.incoming.first() })
            assertEquals("Bearer test-key-123", auth)
            withTimeout(5_000) { socket.close() }
        }
    }
}
