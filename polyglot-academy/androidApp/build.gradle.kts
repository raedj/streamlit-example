import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Android application. Built only with -Ppolyglot.android=true (needs Google Maven + Android SDK).
// Kotlin is compiled by AGP 9's built-in Kotlin support, so the Kotlin Android plugin is not applied.
plugins {
    id("com.android.application")
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.polyglot.academy.android"
    // Compose 1.12 libraries require compiling against API 37; the app targets API 36.
    compileSdk = 37
    // On-device transcription (whisper.cpp) is built from src/main/cpp.
    ndkVersion = "28.2.13676358"
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "4.1.2" } }
    defaultConfig {
        applicationId = "com.polyglot.academy"
        minSdk = 26
        // Google Play has required API 36 for new apps and updates since 2026-08-31 (NEW-07, checked 2026-12-22).
        targetSdk = 36
        // Every build gets a higher version code (minutes since 2026-01-01 UTC), so a newer APK always installs over
        // an older one and Android refuses to put an older build over newer data (ENG-03). -Ppolyglot.versionCode=N overrides it.
        versionCode = providers.gradleProperty("polyglot.versionCode").orNull?.toInt()
            ?: (System.currentTimeMillis() / 60_000L - 29_453_760L).toInt()
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Tesseract's native code is about 8 MB per ABI. 32-bit x86 exists only on old emulators, so it is
        // left out; phones use the ARM ABIs and current emulators x86_64.
        // -Ppolyglot.abis=arm64-v8a builds a much smaller APK for a modern phone (ARC-08); the default keeps the
        // emulator ABI so the same APK still runs on x86_64 emulators.
        ndk { abiFilters += (providers.gradleProperty("polyglot.abis").orNull ?: "arm64-v8a,armeabi-v7a,x86_64").split(",").map { it.trim() }.filter { it.isNotEmpty() } }
        // The trial edition is the default Android build (UX-08): English, Mandarin and Malay, and a shorter setup
        // (core AppEdition), so frozen languages never reach a phone by accident. -Ppolyglot.trial=false builds the full app.
        buildConfigField("boolean", "TRIAL", (providers.gradleProperty("polyglot.trial").orNull != "false").toString())
    }
    // The release key lives outside the repository: its four values come from ~/.gradle/gradle.properties or the
    // environment (docs/BUILD_AND_RELEASE.md). Without them the release APK is built unsigned, as before.
    val signing = listOf("POLYGLOT_STORE_FILE", "POLYGLOT_STORE_PASSWORD", "POLYGLOT_KEY_ALIAS", "POLYGLOT_KEY_PASSWORD")
        .map { (providers.gradleProperty(it).orNull ?: providers.environmentVariable(it).orNull)?.takeIf(String::isNotBlank) }
    val releaseKey = if (signing.any { it == null }) null else signingConfigs.create("release") {
        storeFile = file(signing[0]!!); storePassword = signing[1]; keyAlias = signing[2]; keyPassword = signing[3]
    }
    buildTypes {
        release {
            // -Ppolyglot.personal=true: the owner's own optimised build, signed like the debug builds so that it installs
            // over them and keeps the data (docs/BUILD_AND_RELEASE.md).
            signingConfig = releaseKey ?: signingConfigs.getByName("debug").takeIf { providers.gradleProperty("polyglot.personal").orNull == "true" }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // A release build, signed with the debug key and profileable, for :benchmark only (ENG-19).
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            proguardFiles("proguard-benchmark.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    // The trial edition leaves out the text-recognition data of the frozen languages (about 5.7 MB; ARC-08).
    // The app lists OCR languages from the files it finds, so those languages simply show no OCR.
    if (providers.gradleProperty("polyglot.trial").orNull != "false") {
        androidResources {
            ignoreAssetsPattern = "!spa.traineddata:!fra.traineddata:!tur.traineddata:!urd.traineddata:" +
                "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~"
        }
    }
    // Compressed native libraries keep the APK download small (they are extracted at install).
    packaging { jniLibs.useLegacyPackaging = true }
    packaging { resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/INDEX.LIST", "META-INF/io.netty.versions.properties") }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// The benchmark build is made only for :benchmark (-Ppolyglot.benchmark=true), not by every build.
androidComponents {
    beforeVariants(selector().withBuildType("benchmark")) { it.enable = providers.gradleProperty("polyglot.benchmark").orNull == "true" }
}

dependencies {
    implementation(project(":ui"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.sqldelight.android.driver)
    implementation(libs.tesseract4android)
    // Installs src/main/baseline-prof.txt at first start, also for an APK installed outside the Play Store (ENG-19).
    implementation(libs.androidx.profileinstaller)
    // Frame timing per screen, logged by debug builds only (MOT-06).
    implementation(libs.androidx.metrics.performance)
    testImplementation(kotlin("test-junit"))
}
