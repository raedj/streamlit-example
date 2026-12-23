package com.polyglot.academy.ui.i18n

/**
 * ADR-014 (docs/MOTIVATION_RULES_AR.md): wording that pressures or blames the learner. Interface and reminder
 * texts must match none of these; tests check every text.
 */
object MotivationRules {
    val english = listOf(
        Regex("""(don'?t|do not|you'?ll|you will|about to|going to) lose""", RegexOption.IGNORE_CASE),
        Regex("""lose your (streak|progress|points)""", RegexOption.IGNORE_CASE),
        Regex("""streak (will|is going to) (end|break|be lost|reset)""", RegexOption.IGNORE_CASE),
        Regex("""\bhurry\b""", RegexOption.IGNORE_CASE),
        Regex("""last chance""", RegexOption.IGNORE_CASE),
        Regex("""too late""", RegexOption.IGNORE_CASE),
        Regex("""disappoint""", RegexOption.IGNORE_CASE),
        Regex("""\blazy\b""", RegexOption.IGNORE_CASE),
        Regex("""\bshame""", RegexOption.IGNORE_CASE),
        Regex("""\bguilty\b""", RegexOption.IGNORE_CASE),
        Regex("""only \d+ (hours?|minutes?) left""", RegexOption.IGNORE_CASE),
        Regex("""(expires|ends) in \d""", RegexOption.IGNORE_CASE),
        Regex("""before midnight""", RegexOption.IGNORE_CASE),
        Regex("""you (missed|skipped) (yesterday|a day|your)""", RegexOption.IGNORE_CASE),
    )
    val arabic = listOf(
        Regex("""ستخسر"""), Regex("""لا تخسر"""), Regex("""لا تضيّع"""), Regex("""لا تضيع"""), Regex("""أسرِع|أسرع!"""),
        Regex("""فرصة أخيرة"""), Regex("""فوات الأوان"""), Regex("""خيّبت|خيبت"""), Regex("""كسول"""),
        Regex("""ستنقطع|ستنكسر"""), Regex("""قبل منتصف الليل"""), Regex("""فاتك يوم"""),
    )

    /** The patterns [text] matches, in the list for its language. */
    fun violations(text: String, arabicText: Boolean): List<String> =
        (if (arabicText) arabic else english).filter { it.containsMatchIn(text) }.map { it.pattern }
}
