# Build and Release

## Identity
- Application id: `com.polyglot.academy` · versionCode: minutes since 2026-01-01 UTC · versionName 0.1.0
- minSdk 26 · targetSdk 36 (Google Play requires it since 2026-08-31) · compileSdk 37 · JVM target 17
- Toolchain: Gradle 9.8.2 (wrapper), Kotlin 2.4.21, Compose Multiplatform 1.12.2, AGP 9.5.0 (verified 2026-10-31: build, tests, debug and release APKs)

## Prerequisites
- JDK 17+ (21 used here)
- For Android: Android SDK (platform 35, build-tools 35) and access to Google Maven.
- For Android since 2026-11-01: NDK 28.2.13676358 and CMake 4.1.2 (`sdkmanager "ndk;28.2.13676358" "cmake;4.1.2"`),
  for the on-device library (whisper.cpp and llama.cpp, one `libpolyglot_ml.so`) built from `androidApp/src/main/cpp`. The native code is always
  built optimised, also in debug builds (unoptimised it is far too slow to use).

## JVM modules (works without Google Maven)
```bash
cd polyglot-academy
./gradlew build -x :ui:desktopTest           # compile all JVM targets, run core/data/uicore tests, verify DB migration
```

## Android type-check (partial, works without Google Maven)
```bash
curl -o /tmp/android-all.jar https://repo1.maven.org/maven2/org/robolectric/android-all/15-robolectric-12650502/android-all-15-robolectric-12650502.jar
./gradlew -Ppolyglot.androidTypecheck=/tmp/android-all.jar :android-typecheck:compileKotlin
```
Compiles the Android sources against real framework classes and stubbed AndroidX signatures. No APK; see
`tools/android-typecheck/README.md` for what it does and does not prove.

## Full build (requires Google Maven)
```bash
echo "sdk.dir=/path/to/Android/sdk" > local.properties
./gradlew :ui:desktopTest                                        # Compose UI flow tests
./gradlew -Ppolyglot.android=true :androidApp:assembleDebug      # debug APK
./gradlew -Ppolyglot.android=true :androidApp:testDebugUnitTest
# Output: androidApp/build/outputs/apk/debug/androidApp-debug.apk
```
Expect some first-compile issues in `androidApp` and `androidMain` (type-checked against the framework, never built with AGP/AndroidX).

## Building on your own computer
1. Install JDK 17+ and the Android SDK (platform 35, build-tools 35), e.g. through Android Studio.
2. Create `polyglot-academy/local.properties`:
   - Windows: `sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk`
   - macOS: `sdk.dir=/Users/<you>/Library/Android/sdk` · Linux: `sdk.dir=/home/<you>/Android/Sdk`
3. Command line: `./gradlew -Ppolyglot.android=true :androidApp:assembleDebug` (Windows: `gradlew.bat ...`).
4. Android Studio: set `polyglot.android=true` in `gradle.properties` before syncing, otherwise the
   `androidApp` module is not included (the default `false` keeps JVM-only builds working without Google Maven).

### First-build troubleshooting
- *Inconsistent JVM-target*: every Android target is set to JVM 17; use JDK 17 or newer as the Gradle JDK.
- *SDK location not found*: `local.properties` is missing or `sdk.dir` is wrong.
- *Could not resolve com.android.tools.build:gradle*: Google Maven is not reachable from that machine.
- Compile errors in `androidApp` or `androidMain`: these sources were type-checked against Android 15
  framework classes but never compiled with AGP/AndroidX; report the error text so it can be fixed.
- A local AI server on another computer in your network needs HTTPS (cleartext is allowed only for
  `127.0.0.1`, `localhost` and the emulator host `10.0.2.2`, see `network_security_config.xml`).

## Trial build
`./gradlew -Ppolyglot.android=true :androidApp:assembleDebug` builds the edition for the first testers, which is the default Android build since UX-08 (2026-12-18) (`AppEdition.TRIAL`): English, Mandarin and Malay are the only languages to learn, the language switcher and "add a language" offer only those three, and onboarding asks only for the app language, the language to learn, level, daily time and privacy. `-Ppolyglot.trial=false` builds the full app. Every build also gets a higher `versionCode` (minutes since 2026-01-01 UTC, or `-Ppolyglot.versionCode=N`), so a newer APK installs over an older one and Android refuses an older one over it. A property change alone does not clear data on a device, so install trial builds on a clean profile.

## Install
```bash
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

## The owner's own build
```bash
./gradlew -Ppolyglot.android=true -Ppolyglot.personal=true -Ppolyglot.abis=arm64-v8a :androidApp:assembleRelease
```
gives `androidApp/build/outputs/apk/release/androidApp-release.apk`: optimised by R8, for 64-bit phones only, and signed with
the debug key, so it installs over the debug builds and they over it, with the data kept. Keep
`androidApp/build/outputs/mapping/release/mapping.txt` of each such APK: without it a crash report from it cannot be read.
It has no StrictMode and no frame log (`PolyglotFrames`); measure those with a debug build.

## Keep the debug key
The app is for the owner's own use (decided 2026-12-22), so the installed APKs are all signed by
`~/.android/debug.keystore` on the build computer. Android installs a new version over the old one only when both have the
same signature. Keep a second copy of that file on another disk; on a new computer, put it back in the same place before the
first build. If it is lost: export the data in the app, uninstall it, install the new build and restore the export.

## Release signing (needs the owner's key; only for publishing)
Create the key once, outside the repository. `keytool` asks for the passwords itself; do not put them on the command line:
```bash
keytool -genkeypair -v -keystore /secure/polyglot.jks -alias polyglot -keyalg RSA -keysize 4096 -validity 10000
```
Keep a second copy somewhere safe: without this file and its password the app can never be updated under the same key.
Then give the build its four values, in `~/.gradle/gradle.properties` or as environment variables:
```
POLYGLOT_STORE_FILE=/secure/polyglot.jks
POLYGLOT_STORE_PASSWORD=…
POLYGLOT_KEY_ALIAS=polyglot
POLYGLOT_KEY_PASSWORD=…
```
`androidApp/build.gradle.kts` reads them; when one is missing the release APK is built unsigned. Never commit keystores
(`*.jks`, `*.keystore` are git-ignored). Build with `./gradlew -Ppolyglot.android=true :androidApp:bundleRelease`.

## Google Play testing requirement
New personal developer accounts must run a closed test with at least 12 testers who stay opted in for 14 days in a row before they can apply for production access (check the current rule in Play Console). The Data safety answers are drafted in docs/PLAY_DATA_SAFETY.md and the trial plan in docs/TRIAL_PLAN_AR.md.

## Desktop verification harness
```bash
./gradlew :desktopApp:run     # needs the Compose runtime → Google Maven (see BLOCKERS B-02)
```

## Editing interface strings
Edit `ui/strings/*.strings` (`KEY ¦ English ¦ Arabic`), then `python3 tools/gen_strings.py`.

## Phone APK size, screenshots and CI (2026-12-19)

- `-Ppolyglot.abis=arm64-v8a` limits native libraries to one ABI for a modern phone; the default keeps `arm64-v8a,armeabi-v7a,x86_64` so the same APK runs on x86_64 emulators. The trial edition also leaves out the OCR data of the frozen languages (Spanish, French, Turkish, Urdu).
- `POLYGLOT_SCREENSHOTS=1 ./gradlew :ui:desktopTest --tests '*ScreenshotTest*'` renders 8 main screens in light/dark, Arabic (RTL)/English (LTR) and text size 1.0/1.3 to `ui/build/screenshots/` (desktop rendering, not a phone).
- `ci/github-actions-build.yml` is a ready GitHub Actions workflow (build, tests, size budget, key scan). It is not active: copy it to `.github/workflows/` in the project's own repository to turn it on.
- Debug builds enable StrictMode (log only).
