package com.polyglot.academy.core

import com.polyglot.academy.core.localai.ModelSlot
import com.polyglot.academy.core.media.StreamingResampler
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** ENG-06 and ENG-07: native models are never freed while answering, and long audio is resampled as it is decoded. */
class NativeSafetyTest {
    /** The resampling done before ENG-07, after the whole file was decoded. */
    private fun batch(src: FloatArray, rate: Int): FloatArray {
        val count = src.size
        if (rate == 16_000) return src.copyOf(count)
        val out = FloatArray((count.toLong() * 16_000 / rate).toInt())
        val step = rate.toDouble() / 16_000
        for (i in out.indices) {
            val pos = i * step
            val j = pos.toInt().coerceAtMost(count - 1)
            val next = (j + 1).coerceAtMost(count - 1)
            val f = (pos - j).toFloat()
            out[i] = src[j] * (1 - f) + src[next] * f
        }
        return out
    }

    @Test fun resamplingWhileDecodingGivesTheSameSamples() {
        for (rate in listOf(48_000, 44_100, 22_050, 16_000, 11_025, 8_000)) for (n in listOf(0, 1, 2, 11, 12, 1_000, 48_001, 100_003)) {
            val src = FloatArray(n) { sin(it * 0.0137f) * 0.8f + (it % 7) * 0.01f }
            val r = StreamingResampler(rate)
            src.forEach(r::push)
            assertContentEquals(batch(src, rate), r.finish(), "$rate Hz, $n samples")
        }
    }

    @Test fun tenMinutesAt48KHzNeverHoldMoreThanTheResult() {
        val r = StreamingResampler(48_000)
        var peak = 0
        for (i in 0 until 48_000 * 600) { r.push(((i % 480) - 240) / 240f); if (i % 480_000 == 0) peak = maxOf(peak, r.capacity) }
        peak = maxOf(peak, r.capacity)
        val out = r.finish()
        assertEquals(16_000 * 600, out.size)
        // Before: 28.8 million floats at 48 kHz, grown by doubling (up to about 230 MB with the copies). Now no more
        // than the result and one 10-second block is held while decoding, and the blocks plus the result at the end
        // stay under 80 MB.
        assertTrue(peak <= out.size + 160_000, "held $peak samples for ${out.size}")
        val megabytes = (peak.toLong() + out.size) * 4 / 1_000_000
        assertTrue(megabytes < 80, "about $megabytes MB")
    }

    @Test fun deletingAModelWhileItAnswersStopsTheAnswerBeforeFreeingIt() = runTest {
        val events = mutableListOf<String>()
        val stopped = CompletableDeferred<Unit>()
        val slot = ModelSlot<Int>(free = { events += "free $it" }, cancel = { events += "cancel $it"; stopped.complete(Unit) })
        val answer = launch {
            slot.use("qwen", { events += "load"; 7 }) { h -> events += "answering $h"; stopped.await(); yield(); events += "stopped $h" }
        }
        yield()
        slot.release("qwen")
        answer.join()
        assertEquals(listOf("load", "answering 7", "cancel 7", "stopped 7", "free 7"), events)
        assertEquals(null, slot.loadedId)
    }

    @Test fun choosingAnotherModelFreesTheFirstAndReleasingAnIdleModelFreesItAtOnce() = runTest {
        val events = mutableListOf<String>()
        var next = 0
        val slot = ModelSlot<Int>(free = { events += "free $it" }, cancel = { events += "cancel $it" })
        slot.use("a", { ++next }) { }
        slot.use("a", { ++next }) { }
        slot.use("b", { ++next }) { }
        slot.release("a")
        slot.release("b")
        assertEquals(listOf("free 1", "free 2"), events)
    }
}
