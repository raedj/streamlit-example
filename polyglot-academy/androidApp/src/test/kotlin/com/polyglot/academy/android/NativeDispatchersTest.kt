package com.polyglot.academy.android

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertTrue

/** ENG-21: while both engines are busy, every Default thread is still free for the rest of the app. */
class NativeDispatchersTest {
    @Test fun busyEnginesLeaveTheDefaultPoolFree() = runBlocking {
        val release = CountDownLatch(1)
        val started = CountDownLatch(2)
        val engines = listOf(NativeDispatchers.llama, NativeDispatchers.whisper).map { d ->
            launch(d) { started.countDown(); release.await(10, TimeUnit.SECONDS) } // a native call holding its thread
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        // One task per core on Default, each waiting for all the others: it completes only if no Default thread is taken.
        val cores = Runtime.getRuntime().availableProcessors()
        val all = CyclicBarrier(cores)
        val met = (1..cores).map { async(Dispatchers.Default) { runCatching { all.await(3, TimeUnit.SECONDS) }.isSuccess } }.awaitAll()
        release.countDown(); engines.forEach { it.join() }
        assertTrue(met.all { it }, "a Default thread was taken by an engine")
        // Each engine runs one job at a time.
        var inside = 0; var most = 0
        (1..4).map { launch(NativeDispatchers.llama) { inside++; most = maxOf(most, inside); Thread.sleep(20); inside-- } }.forEach { it.join() }
        assertTrue(most == 1)
        withContext(NativeDispatchers.whisper) { }
    }
}
