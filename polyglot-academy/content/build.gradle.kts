import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Generated learning data (ARC-10): the word lists and the Chinese stroke medians, written by
// tools/gen_wordlists.py and tools/gen_strokes.py from the files beside this one. Plain strings with no
// dependencies, so a change to app logic in :core no longer recompiles 11 MB of data.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

val androidEnabled = providers.gradleProperty("polyglot.android").orNull == "true"
if (androidEnabled) {
    apply(plugin = "com.android.kotlin.multiplatform.library")
    extra["androidNamespace"] = "com.polyglot.academy.content"
    apply(from = rootProject.file("gradle/android-library.gradle"))
}

kotlin {
    jvm("desktop") { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
}
