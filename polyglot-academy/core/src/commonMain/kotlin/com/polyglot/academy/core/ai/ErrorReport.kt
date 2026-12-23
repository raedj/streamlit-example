package com.polyglot.academy.core.ai

/**
 * Text a learner can copy from a failed provider test and paste into a report (K-34).
 * Anything that looks like a key or token is replaced before it leaves the screen, so the
 * copied text is safe to share even if a server echoed a key back in its error.
 */
object ErrorReport {
    private val secretPatterns = listOf(
        Regex("""AIza[0-9A-Za-z_\-]{20,}"""),              // Google
        Regex("""sk-[A-Za-z0-9_\-]{16,}"""),                // OpenAI, OpenRouter (sk-or-…), Anthropic, DeepSeek
        Regex("""(?i)(bearer\s+)[A-Za-z0-9._\-]{12,}"""),   // Authorization header values
        Regex("""(?i)((?:api[_-]?key|key|token|subscription-key)\s*[=:]\s*)[^\s&"',]+"""),
        Regex("""[A-Za-z0-9_\-]{32,}"""),                    // any other long token-like run
        Regex("""sk-[A-Za-z0-9_\-]{8,}"""),                 // shorter keys of the same shape
        Regex("""(?i)((?:authorization|x-api-key)\s*[:=]?\s*)[A-Za-z0-9._\-]{8,}"""),
    )

    fun redact(text: String): String = secretPatterns.fold(text) { acc, re ->
        re.replace(acc) { m -> if (m.groupValues.size > 1 && m.groupValues[1].isNotEmpty()) m.groupValues[1] + "[removed]" else "[removed]" }
    }

    /** What a learner copies from Help: versions and languages, then the end of the crash journal if there is one. Keys are removed. */
    fun forSupport(version: String, platform: String, interfaceLanguage: String, learning: String, crashJournal: String?): String = redact(buildString {
        append("Polyglot Academy ").append(version).append(" · ").append(platform)
        append("\nInterface: ").append(interfaceLanguage).append(" · Learning: ").append(learning)
        crashJournal?.takeIf { it.isNotBlank() }?.let { append("\n\n").append(it.takeLast(4000)) }
    })

    /** One line for a report: which provider and model, then the message, with keys removed. */
    fun forClipboard(provider: String, model: String?, message: String): String =
        redact("Polyglot Academy · $provider" + (model?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "") + ": " + message)
}
