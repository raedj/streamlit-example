package com.polyglot.academy.core

import com.polyglot.academy.core.ai.ChatMessage
import com.polyglot.academy.core.ai.ChatRequest
import com.polyglot.academy.core.ai.ChatResponse
import com.polyglot.academy.core.ai.ChatRole
import com.polyglot.academy.core.ai.CloudBudget
import com.polyglot.academy.core.ai.CloudBudgets
import com.polyglot.academy.core.ai.CloudDay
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
        val st = CloudBudgets.status(CloudBudget(), CloudBudgets.addRequest(CloudDay(), 1_000_000, estimated = false))
        assertEquals(1_000_000, st.tokensUsed)
        assertNull(st.tokenShare)
        assertFalse(st.tokensWarning || st.tokensReached || st.voiceReached)
        assertNull(st.voiceSecondsLeft)
    }

    @Test
    fun warnsAtEightyPercentAndStopsAtTheLimit() {
        val b = CloudBudget(dailyTokenLimit = 1_000, dailyVoiceMinutes = 10)
        var d = CloudBudgets.addRequest(CloudDay(), 790, estimated = false)
        assertFalse(CloudBudgets.status(b, d).tokensWarning)
        d = CloudBudgets.addRequest(d, 10, estimated = true)
        CloudBudgets.status(b, d).let { assertTrue(it.tokensWarning); assertFalse(it.tokensReached); assertEquals(10, it.day.estimatedTokens); assertEquals(2, it.day.requests) }
        d = CloudBudgets.addRequest(d, 200, estimated = false)
        assertTrue(CloudBudgets.status(b, d).tokensReached)
        // Another day is counted apart.
        assertEquals(0, CloudBudgets.status(b, CloudDay()).tokensUsed)
        d = CloudBudgets.addVoice(d, 9 * 60)
        CloudBudgets.status(b, d).let { assertTrue(it.voiceWarning); assertFalse(it.voiceReached); assertEquals(60, it.voiceSecondsLeft) }
        d = CloudBudgets.addVoice(d, 120)
        CloudBudgets.status(b, d).let { assertTrue(it.voiceReached); assertEquals(0, it.voiceSecondsLeft) }
    }

    @Test
    fun reportedTokensAreUsedAndMissingOnesAreEstimatedFromTheText() {
        val request = ChatRequest("x".repeat(40), listOf(ChatMessage(ChatRole.USER, "y".repeat(40))), emptySet())
        assertEquals(15L to false, CloudBudgets.tokensOf(ChatResponse("ok", ProviderId.OPENAI, "m", 10, 5), request))
        val (estimate, estimated) = CloudBudgets.tokensOf(ChatResponse("z".repeat(40), ProviderId.OPENAI, "m"), request)
        assertTrue(estimated)
        assertEquals(31L, estimate)
    }

}
