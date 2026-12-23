package com.polyglot.academy.data

import com.polyglot.academy.core.service.AppServices
import com.polyglot.academy.core.util.FixedTimeSource
import com.polyglot.academy.core.util.SequentialIdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

/** BUG-16: a write started as a screen closes finishes after the screen's own scope is gone. */
class DurableScopeTest {
    private val clock = FixedTimeSource(1_761_300_000_000L)
    private val store = SqlStore(createJvmDriver(), Dispatchers.IO, TimeZone.UTC, clock)
    private val app = AppServices(store, FakePlatform(), HttpClient(), clock, SequentialIdGenerator())

    @Test fun aWriteStartedAsTheScreenClosesStillFinishes() = runBlocking {
        val screen = CoroutineScope(Job() + Dispatchers.Default)
        val written = CompletableDeferred<String>()
        screen.launch { app.durable.launch { delay(50); written.complete("saved") } }
        delay(10); screen.cancel() // the screen is popped before the write runs
        assertEquals("saved", withTimeout(2_000) { written.await() })
    }
}
