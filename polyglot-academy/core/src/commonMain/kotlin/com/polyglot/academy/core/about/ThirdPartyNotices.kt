package com.polyglot.academy.core.about

import com.polyglot.academy.core.about.generated.LicenseTexts

/**
 * One third-party work shipped in the app, with the notice its licence asks us to show (ENG-05).
 * [groups] are the Maven groups it covers (a trailing * matches any suffix) and [nativeLibs] the native
 * libraries. ThirdPartyNoticesTest checks the groups; `python tools/gen_licenses.py --check-apk <apk>` checks
 * the native libraries in a built APK.
 */
data class ThirdPartyNotice(
    val name: String,
    val license: String,
    val text: String,
    val credit: String? = null,
    val groups: List<String> = emptyList(),
    val nativeLibs: List<String> = emptyList(),
)

object ThirdPartyNotices {
    private const val APACHE = "Apache License 2.0"

    val all: List<ThirdPartyNotice> = listOf(
        ThirdPartyNotice("Kotlin and kotlinx libraries", APACHE, LicenseTexts.APACHE_2, "JetBrains s.r.o. and Kotlin contributors",
            groups = listOf("org.jetbrains", "org.jetbrains.kotlin", "org.jetbrains.kotlinx")),
        ThirdPartyNotice("Compose Multiplatform, Jetpack Compose, AndroidX and Material Icons", APACHE, LicenseTexts.APACHE_2,
            "The Android Open Source Project, Google and JetBrains s.r.o.", groups = listOf("org.jetbrains.compose.*", "org.jetbrains.androidx.*", "androidx.*", "com.google.guava")),
        ThirdPartyNotice("Ktor", APACHE, LicenseTexts.APACHE_2, "JetBrains s.r.o.", groups = listOf("io.ktor")),
        ThirdPartyNotice("SQLDelight, OkHttp and Okio", APACHE, LicenseTexts.APACHE_2, "Square, Inc.",
            groups = listOf("app.cash.sqldelight", "com.squareup.okhttp3", "com.squareup.okio")),
        ThirdPartyNotice("Public Suffix List (inside OkHttp)", "Mozilla Public License 2.0", LicenseTexts.PUBLIC_SUFFIX),
        ThirdPartyNotice("JSpecify", APACHE, LicenseTexts.APACHE_2, "The JSpecify Authors", groups = listOf("org.jspecify")),
        ThirdPartyNotice("SLF4J", "MIT License", LicenseTexts.SLF4J_MIT, groups = listOf("org.slf4j")),
        ThirdPartyNotice("Tesseract OCR, its language data and Tesseract4Android", APACHE, LicenseTexts.APACHE_2,
            "Tesseract OCR authors; Adaptech s.r.o., Robert P\u00f6sel", groups = listOf("cz.adaptech.tesseract4android"), nativeLibs = listOf("libtesseract.so")),
        ThirdPartyNotice("Leptonica", "BSD 2-Clause License", LicenseTexts.LEPTONICA, nativeLibs = listOf("libleptonica.so")),
        ThirdPartyNotice("libjpeg", "Independent JPEG Group License", LicenseTexts.IJG,
            "This software is based in part on the work of the Independent JPEG Group.", nativeLibs = listOf("libjpeg.so")),
        ThirdPartyNotice("libpng", "PNG Reference Library License", LicenseTexts.LIBPNG, nativeLibs = listOf("libpngx.so")),
        ThirdPartyNotice("whisper.cpp, llama.cpp and ggml", "MIT License", LicenseTexts.GGML_MIT,
            "Includes MIT-licensed code from YaRN (Copyright (c) 2023 Jeffrey Quesnelle and Bowen Peng) and ggllm.cpp.", nativeLibs = listOf("libpolyglot_ml.so")),
        ThirdPartyNotice("llamafile matrix code (inside ggml)", "MIT License", LicenseTexts.LLAMAFILE_MIT),
        ThirdPartyNotice("Skiko and SQLite JDBC (desktop edition only)", APACHE, LicenseTexts.APACHE_2, "JetBrains s.r.o.; Taro L. Saito and contributors",
            groups = listOf("org.jetbrains.skiko", "org.xerial")),
        ThirdPartyNotice("Noto Nastaliq Urdu font", "SIL Open Font License 1.1", LicenseTexts.NOTO_OFL),
        ThirdPartyNotice("Chinese stroke-order data", "Arphic Public License", LicenseTexts.ARPHIC,
            "Modified from Make Me a Hanzi (github.com/skishore/makemeahanzi), derived from the fonts Arphic PL KaitiM GB and Arphic PL UKai. " +
                "Changes: only the characters this app uses, stroke medians only, rescaled coordinates."),
    )

    fun coversGroup(group: String): Boolean = all.any { n ->
        n.groups.any { if (it.endsWith(".*")) group.startsWith(it.dropLast(1)) else it == group }
    }
}
