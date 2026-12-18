package com.polyglot.academy.core

import com.polyglot.academy.core.ai.ChatMessage
import com.polyglot.academy.core.ai.ChatRequest
import com.polyglot.academy.core.ai.ChatResponse
import com.polyglot.academy.core.ai.ChatRole
import com.polyglot.academy.core.ai.CloudBudget
import com.polyglot.academy.core.ai.CloudBudgets
import com.polyglot.academy.core.ai.ProviderId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Counting cloud AI use per day against the learner's limits (ADVISORY_BOARD REC-016). */
class CloudBudgetTest {
    private val day = "2026-12-18"

    @Test
    fun withoutLimitsNothingWarnsOrStops() {
        val b = CloudBudgets.addRequest(CloudBudget(), day, 1_000_000, estimated = false)
        val st = CloudBudgets.status(b, day)
        assertEquals(1_000_000, st.tokensUsed)
        assertNull(st.tokenShare)
        assertFalse(st.tokensWarning || st.tokensReached || st.voiceReached)
        assertNull(st.voiceSecondsLeft)
    }

    @Test
    fun warnsAtEightyPercentAndStopsAtTheLimit() {
        var b = CloudBudget(dailyTokenLimit = 1_000, dailyVoiceMinutes = 10)
        b = CloudBudgets.addRequest(b, day, 790, estimated = false)
        assertFalse(CloudBudgets.status(b, day).tokensWarning)
        b = CloudBudgets.addRequest(b, day, 10, estimated = true)
        CloudBudgets.status(b, day).let { assertTrue(it.tokensWarning); assertFalse(it.tokensReached); assertEquals(10, it.day.estimatedTokens); assertEquals(2, it.day.requests) }
        b = CloudBudgets.addRequest(b, day, 200, estimated = false)
        assertTrue(CloudBudgets.status(b, day).tokensReached)
        // Another day is counted apart.
        assertEquals(0, CloudBudgets.status(b, "2026-12-19").tokensUsed)
        b = CloudBudgets.addVoice(b, day, 9 * 60)
        CloudBudgets.status(b, day).let { assertTrue(it.voiceWarning); assertFalse(it.voiceReached); assertEquals(60, it.voiceSecondsLeft) }
        b = CloudBudgets.addVoice(b, day, 120)
        CloudBudgets.status(b, day).let { assertTrue(it.voiceReached); assertEquals(0, it.voiceSecondsLeft) }
    }

    @Test
    fun reportedTokensAreUsedAndMissingOnesAreEstimatedFromTheText() {
        val request = ChatRequest("x".repeat(40), listOf(ChatMessage(ChatRole.USER, "y".repeat(40))), emptySet())
        assertEquals(15L to false, CloudBudgets.tokensOf(ChatResponse("ok", ProviderId.OPENAI, "m", 10, 5), request))
        val (estimate, estimated) = CloudBudgets.tokensOf(ChatResponse("z".repeat(40), ProviderId.OPENAI, "m"), request)
        assertTrue(estimated)
        assertEquals(31L, estimate)
    }

    @Test
    fun onlyTheLastMonthIsKept() {
        var b = CloudBudget()
        for (d in 1..40) b = CloudBudgets.addRequest(b, "2026-11-${d.toString().padStart(2, '0')}".let { if (d > 30) "2026-12-${(d - 30).toString().padStart(2, '0')}" else it }, 1, false)
        assertEquals(CloudBudgets.KEEP_DAYS, b.days.size)
        assertTrue("2026-11-01" !in b.days && "2026-12-10" in b.days)
    }
}
