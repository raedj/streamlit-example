package com.polyglot.academy.core.localai

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The one native model kept loaded between answers (ENG-06). It is used, swapped and freed under one lock, so
 * deleting a model while it is answering first stops the answer and frees the model only after it has stopped;
 * native memory is never freed while it is in use.
 */
class ModelSlot<H : Any>(private val free: (H) -> Unit, private val cancel: (H) -> Unit) {
    private val lock = Mutex()
    private var current: Pair<String, H>? = null
    @kotlin.concurrent.Volatile private var inUse: Pair<String, H>? = null

    /** Runs [block] with model [id], loading it with [load] (and freeing another one) when needed. */
    suspend fun <T> use(id: String, load: () -> H, block: suspend (H) -> T): T = lock.withLock {
        val held = current
        val handle = if (held != null && held.first == id) held.second else {
            held?.let { free(it.second); current = null }
            load().also { current = id to it }
        }
        inUse = id to handle
        try { block(handle) } finally { inUse = null }
    }

    /** Stops an answer of [id] in progress, waits for it to end, then frees [id] if it is loaded. */
    suspend fun release(id: String) {
        inUse?.takeIf { it.first == id }?.let { cancel(it.second) }
        lock.withLock { current?.takeIf { it.first == id }?.let { free(it.second); current = null } }
    }

    val loadedId: String? get() = current?.first
}
