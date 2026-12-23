package com.polyglot.academy.android

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi

/**
 * ENG-21: llama.cpp and whisper.cpp hold their thread for seconds at a time. On Dispatchers.Default
 * (one thread per core) that left fewer threads for the rest of the app; each engine now has one
 * thread of its own, taken from the IO pool, which grows when threads block.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object NativeDispatchers {
    val llama: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
    val whisper: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
}
