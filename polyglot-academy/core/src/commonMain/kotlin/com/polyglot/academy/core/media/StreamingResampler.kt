package com.polyglot.academy.core.media

/**
 * Turns decoded audio into 16 kHz samples while it is decoded (ENG-07), so a long file at 48 kHz never sits in
 * memory at its original rate. Ten minutes end as 9.6 million floats (38 MB) instead of about 29 million plus
 * the copies made while growing them. The result is the same linear interpolation as resampling afterwards.
 */
class StreamingResampler(private val inRate: Int, private val outRate: Int = 16_000) {
    private val step = inRate.toDouble() / outRate
    /** Ten seconds a block, filled one after another: growing never copies, and at most one block is spare. */
    private val block = maxOf(1, outRate * 10)
    private val blocks = ArrayList<FloatArray>()
    private var size = 0
    /** Input samples seen. */
    private var count = 0L
    private var previous = 0f
    /** Next output index whose left input sample has not been seen with its right neighbour yet. */
    private var next = 0L

    val samplesIn: Long get() = count

    fun push(sample: Float) {
        if (inRate == outRate) { append(sample); count++; return }
        if (count > 0) {
            // Every output whose position lies between sample count-1 and this one can be computed now.
            val left = count - 1
            while (true) {
                val pos = next * step
                val j = pos.toLong()
                if (j != left) break
                val f = (pos - j).toFloat()
                append(previous * (1 - f) + sample * f)
                next++
            }
        }
        previous = sample
        count++
    }

    /** The samples at [outRate]; the last input sample is used alone where it has no right neighbour. */
    fun finish(): FloatArray {
        if (inRate != outRate && count > 0) {
            val total = count * outRate / inRate
            // Outputs past the end are dropped; the last ones use the last sample on both sides, as before.
            if (size > total) size = total.toInt()
            while (next < total) {
                val pos = next * step
                val f = (pos - pos.toLong()).toFloat()
                append(previous * (1 - f) + previous * f)
                next++
            }
        }
        val result = FloatArray(size)
        var at = 0
        for (b in blocks) { if (at >= size) break; val n = minOf(block, size - at); b.copyInto(result, at, 0, n); at += n }
        blocks.clear()
        return result
    }

    /** Room held now, in samples: what the decoder keeps in memory at most, besides the result made at the end. */
    val capacity: Int get() = blocks.size * block

    private fun append(v: Float) {
        if (size == blocks.size * block) blocks += FloatArray(block)
        blocks[size / block][size % block] = v
        size++
    }
}
