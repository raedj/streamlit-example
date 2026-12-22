package com.polyglot.academy.core.ai

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.utils.io.readLine
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

internal val providerJson = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false }

/** Credentials are fetched lazily per request so they are never held in long-lived objects. */
fun interface CredentialSource {
    suspend fun apiKey(provider: ProviderId): String?
}

internal suspend fun postJson(
    client: HttpClient,
    provider: ProviderId,
    url: String,
    headers: Map<String, String>,
    body: JsonObject,
    timeoutMillis: Long,
): JsonObject {
    val text: String
    val status: Int
    var retryAfter: Long? = null
    try {
        val response = withTimeout(timeoutMillis) {
            client.post(url) {
                contentType(ContentType.Application.Json)
                headers.forEach { (k, v) -> header(k, v) }
                setBody(body.toString())
            }
        }
        status = response.status.value
        retryAfter = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.times(1000)
        text = withTimeout(timeoutMillis) { response.bodyAsText() }
    } catch (e: TimeoutCancellationException) {
        throw AiError.Timeout(provider)
    } catch (e: CancellationException) {
        throw e
    } catch (e: AiError) {
        throw e
    } catch (e: Exception) {
        throw AiError.Network(provider, networkFailureKind(e))
    }
    if (status !in 200..299) throw classifyHttpError(provider, status, text, retryAfter)
    return try {
        providerJson.parseToJsonElement(text).jsonObject
    } catch (e: Exception) {
        throw AiError.InvalidResponse(provider, "body is not a JSON object")
    }
}

/**
 * Sends [body] and reads the answer as server-sent events (ARC-14), giving each event's JSON to [onEvent]. A server
 * that ignores the wish to stream and answers in one piece is accepted: its JSON is returned, otherwise null.
 * [timeoutMillis] is how long the server may stay silent, not how long the whole answer may take.
 */
internal suspend fun postEvents(
    client: HttpClient, provider: ProviderId, url: String, headers: Map<String, String>, body: JsonObject, timeoutMillis: Long,
    onEvent: (JsonObject) -> Unit,
): JsonObject? {
    try {
        // The limit is renewed with every line, so the request runs outside it and is cancelled when it passes.
        return kotlinx.coroutines.coroutineScope {
            val activity = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
            val request = async {
                client.preparePost(url) {
                    contentType(ContentType.Application.Json)
                    headers.forEach { (k, v) -> header(k, v) }
                    setBody(body.toString())
                }.execute { response ->
                    val status = response.status.value
                    if (status !in 200..299 || response.contentType()?.match(ContentType.Text.EventStream) != true) {
                        val text = response.bodyAsText()
                        if (status !in 200..299) throw classifyHttpError(provider, status, text, response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.times(1000))
                        return@execute parseObject(provider, text)
                    }
                    val lines = response.bodyAsChannel()
                    val data = StringBuilder()
                    while (true) {
                        val line = lines.readLine()
                        activity.trySend(Unit)
                        if (line != null && line.startsWith("data:")) data.append(line.substring(5).trimStart())
                        // An empty line ends an event; so does the end of the answer. Lines starting with ':' only keep the connection open.
                        else if (line.isNullOrEmpty() && data.isNotEmpty()) {
                            val text = data.toString(); data.clear()
                            if (text.trim() == "[DONE]") break
                            val event = parseObject(provider, text)
                            // A failure after the answer has begun comes as an event, because the status was already sent.
                            if (event["error"] != null && event["error"] !is kotlinx.serialization.json.JsonNull) throw classifyHttpError(provider, event.path("error", "code").int() ?: 500, text, null)
                            onEvent(event)
                        }
                        if (line == null) break
                    }
                    null
                }
            }
            // A timeout alone would only end this coroutine quietly, so it is turned into an error that stops the request.
            val watch = launch {
                while (true) kotlinx.coroutines.withTimeoutOrNull(timeoutMillis) { activity.receive() } ?: throw AiError.Timeout(provider)
            }
            request.await().also { watch.cancel() }
        }
    } catch (e: TimeoutCancellationException) {
        throw AiError.Timeout(provider)
    } catch (e: CancellationException) {
        throw e
    } catch (e: AiError) {
        throw e
    } catch (e: Exception) {
        throw AiError.Network(provider, networkFailureKind(e))
    }
}

private fun parseObject(provider: ProviderId, text: String): JsonObject =
    try { providerJson.parseToJsonElement(text).jsonObject } catch (e: Exception) { throw AiError.InvalidResponse(provider, "body is not a JSON object") }

internal suspend fun getJson(client: HttpClient, provider: ProviderId, url: String, headers: Map<String, String>, timeoutMillis: Long): JsonObject {
    val status: Int
    val text: String
    try {
        val response = withTimeout(timeoutMillis) { client.get(url) { headers.forEach { (k, v) -> header(k, v) } } }
        status = response.status.value
        text = withTimeout(timeoutMillis) { response.bodyAsText() }
    } catch (e: TimeoutCancellationException) {
        throw AiError.Timeout(provider)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw AiError.Network(provider, networkFailureKind(e))
    }
    if (status !in 200..299) throw classifyHttpError(provider, status, text, null)
    return try { providerJson.parseToJsonElement(text).jsonObject } catch (e: Exception) { throw AiError.InvalidResponse(provider, "body is not a JSON object") }
}

/**
 * The most telling exception type in the chain (the HTTP client often wraps the real one), so the
 * learner can be told "the address was not found" or "a secure connection failed" instead of only
 * "network error". Only the type name is kept: messages may contain addresses or headers.
 */
internal fun networkFailureKind(e: Throwable): String {
    val names = generateSequence(e) { it.cause.takeIf { c -> c !== it } }.take(8).mapNotNull { it::class.simpleName }.toList()
    val telling = listOf("UnknownHost", "SSL", "Certificate", "CertPath", "ConnectException", "NoRouteToHost", "SocketTimeout", "PortUnreachable", "URLParser", "URLDecode")
    return names.firstOrNull { n -> telling.any { it in n } } ?: names.firstOrNull() ?: "IO"
}

internal fun classifyHttpError(provider: ProviderId, status: Int, body: String, retryAfterMillis: Long?): AiError {
    val lower = body.lowercase()
    return when {
        status == 401 || status == 403 -> AiError.Authentication(provider)
        status == 402 -> AiError.QuotaExceeded(provider)
        status == 429 && ("insufficient_quota" in lower || "billing" in lower || "resource_exhausted" in lower && "quota" in lower) ->
            AiError.QuotaExceeded(provider)
        status == 429 -> AiError.RateLimited(provider, retryAfterMillis)
        // Gemini answers a wrong key with 400 INVALID_ARGUMENT / API_KEY_INVALID, not 401.
        status == 400 && ("api_key_invalid" in lower || "api key not valid" in lower || "invalid_api_key" in lower || "invalid api key" in lower) ->
            AiError.Authentication(provider)
        status == 400 && "location is not supported" in lower -> AiError.RegionNotSupported(provider)
        status == 404 -> AiError.InvalidResponse(provider, "model or endpoint not found (HTTP 404)")
        status >= 500 -> AiError.Server(provider, status)
        "safety" in lower || "content_filter" in lower || "content_policy" in lower -> AiError.ContentFiltered(provider)
        else -> AiError.InvalidResponse(provider, "HTTP $status" + (providerErrorMessage(body)?.let { ": $it" } ?: ""))
    }
}

/** The provider's own short error text (e.g. error.message), without anything that looks like a key. */
internal fun providerErrorMessage(body: String): String? {
    val json = runCatching { providerJson.parseToJsonElement(body) }.getOrNull() ?: return null
    val msg = (json.path("error", "message") ?: json.path("message") ?: json.path("error")).str()?.trim()
    return msg?.takeIf { it.isNotEmpty() }?.let { SecretRedactor.redact(it).take(200) }
}

internal fun JsonElement?.path(vararg keys: Any): JsonElement? {
    var cur: JsonElement? = this
    for (k in keys) {
        cur = when (k) {
            is String -> (cur as? JsonObject)?.get(k)
            is Int -> (cur as? kotlinx.serialization.json.JsonArray)?.getOrNull(k)
            else -> null
        }
        if (cur == null) return null
    }
    return cur
}

internal fun JsonElement?.str(): String? = (this as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
internal fun JsonElement?.int(): Int? = (this as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
