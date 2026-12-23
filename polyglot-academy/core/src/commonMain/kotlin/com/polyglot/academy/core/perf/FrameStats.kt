package com.polyglot.academy.core.perf

/**
 * Frame times per screen, as JankStats reports them in debug builds (MOT-06). Kept small: a fixed number of
 * recent frames per screen, so a long session never grows it. The budget in docs/PERF_BUDGET.json is a jank
 * share of at most 5% and a 90th percentile of at most 12 ms.
 */
class FrameStats(private val keep: Int = 2_000) {
    data class Summary(val screen: String, val frames: Int, val janky: Int, val p90Millis: Double) {
        val jankShare: Double get() = if (frames == 0) 0.0 else janky.toDouble() / frames
        fun withinBudget(maxJankShare: Double = 0.05, maxP90Millis: Double = 12.0) = jankShare <= maxJankShare && p90Millis <= maxP90Millis
        override fun toString() = "$screen: $frames frames, ${(jankShare * 1000).toLong() / 10.0}% janky, P90 ${(p90Millis * 10).toLong() / 10.0} ms"
    }

    private class Ring(size: Int) {
        val nanos = LongArray(size); val jank = BooleanArray(size); var next = 0; var count = 0
    }

    private val screens = LinkedHashMap<String, Ring>()

    fun record(screen: String, durationNanos: Long, isJank: Boolean) {
        val r = screens.getOrPut(screen) { Ring(keep) }
        r.nanos[r.next] = durationNanos; r.jank[r.next] = isJank
        r.next = (r.next + 1) % keep; if (r.count < keep) r.count++
    }

    fun summaries(): List<Summary> = screens.map { (name, r) ->
        val times = r.nanos.copyOf(r.count).sorted()
        // Nearest-rank 90th percentile: the smallest time that at least 90% of the frames do not exceed.
        val p90 = if (times.isEmpty()) 0.0 else times[((times.size * 9 + 9) / 10 - 1).coerceIn(0, times.size - 1)] / 1_000_000.0
        Summary(name, r.count, (0 until r.count).count { r.jank[it] }, p90)
    }

    fun clear() = screens.clear()
}
