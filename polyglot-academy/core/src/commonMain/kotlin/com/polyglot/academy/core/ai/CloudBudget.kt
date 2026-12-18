package com.polyglot.academy.core.ai

import kotlinx.serialization.Serializable

/** What cloud AI used on one day: tokens (reported by the provider, or estimated), requests and live-call seconds. */
@Serializable
data class CloudDay(val tokens: Long = 0, val estimatedTokens: Long = 0, val requests: Int = 0, val voiceSeconds: Long = 0)

/**
 * Optional daily limits on cloud AI that the learner pays for with their own key (ADVISORY_BOARD REC-016), and
 * what was used per day. Counted in tokens and minutes, not money: prices differ by model and change.
 * Local servers and on-device models are free and not counted.
 */
@Serializable
data class CloudBudget(
    /** Null = no limit. */
    val dailyTokenLimit: Long? = null,
    val dailyVoiceMinutes: Int? = null,
    /** "2026-12-18" -> use; only the last [CloudBudgets.KEEP_DAYS] days are kept. */
    val days: Map<String, CloudDay> = emptyMap(),
)

data class BudgetStatus(
    val day: CloudDay,
    val tokenLimit: Long?,
    val voiceLimitSeconds: Long?,
) {
    val tokensUsed: Long get() = day.tokens + day.estimatedTokens
    val tokenShare: Double? get() = tokenLimit?.takeIf { it > 0 }?.let { tokensUsed.toDouble() / it }
    val voiceShare: Double? get() = voiceLimitSeconds?.takeIf { it > 0 }?.let { day.voiceSeconds.toDouble() / it }
    val tokensWarning: Boolean get() = (tokenShare ?: 0.0) >= CloudBudgets.WARN_AT
    val tokensReached: Boolean get() = (tokenShare ?: 0.0) >= 1.0
    val voiceWarning: Boolean get() = (voiceShare ?: 0.0) >= CloudBudgets.WARN_AT
    val voiceReached: Boolean get() = (voiceShare ?: 0.0) >= 1.0
    /** Live-call seconds left today, or null without a limit. */
    val voiceSecondsLeft: Long? get() = voiceLimitSeconds?.let { (it - day.voiceSeconds).coerceAtLeast(0) }
}

object CloudBudgets {
    const val KEEP_DAYS = 31
    const val WARN_AT = 0.8
    /** Rough tokens per character when a provider does not report usage. */
    private const val CHARS_PER_TOKEN = 4

    fun status(budget: CloudBudget, dayKey: String) =
        BudgetStatus(budget.days[dayKey] ?: CloudDay(), budget.dailyTokenLimit, budget.dailyVoiceMinutes?.let { it * 60L })

    /** Tokens for one answered request: the provider's own count, or an estimate from the text length. */
    fun tokensOf(response: ChatResponse, request: ChatRequest): Pair<Long, Boolean> {
        val reported = (response.inputTokens ?: 0) + (response.outputTokens ?: 0)
        if (response.inputTokens != null || response.outputTokens != null) return reported.toLong() to false
        val chars = request.system.length + request.messages.sumOf { it.content.length } + response.text.length
        return (chars / CHARS_PER_TOKEN + 1).toLong() to true
    }

    fun addRequest(budget: CloudBudget, dayKey: String, tokens: Long, estimated: Boolean): CloudBudget = update(budget, dayKey) { d ->
        if (estimated) d.copy(estimatedTokens = d.estimatedTokens + tokens, requests = d.requests + 1)
        else d.copy(tokens = d.tokens + tokens, requests = d.requests + 1)
    }

    fun addVoice(budget: CloudBudget, dayKey: String, seconds: Long): CloudBudget =
        if (seconds <= 0) budget else update(budget, dayKey) { it.copy(voiceSeconds = it.voiceSeconds + seconds) }

    private fun update(budget: CloudBudget, dayKey: String, f: (CloudDay) -> CloudDay): CloudBudget {
        val days = budget.days + (dayKey to f(budget.days[dayKey] ?: CloudDay()))
        // Day keys are ISO dates, so they sort in time order.
        return budget.copy(days = days.toList().sortedBy { it.first }.takeLast(KEEP_DAYS).toMap())
    }
}
