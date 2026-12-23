# Known vulnerabilities in the libraries (ENG-23)

**How to run it** (about two minutes), from the project root, with [osv-scanner](https://github.com/google/osv-scanner):

1. `gradlew -I tools/list-dependencies.init.gradle writeDependencyLists -Ppolyglot.android=true --no-configuration-cache`
2. `osv-scanner scan source --lockfile gradle.lockfile:build/osv/shipped/gradle.lockfile`
3. the same with `build/osv/other/gradle.lockfile`

`shipped` is what the release APK resolves (`releaseRuntimeClasspath`). `other` is the desktop app, tests, compilers
and Gradle plugins. The scanner sends library names and versions to osv.dev, nothing else from the project.

## Result of 2026-12-22 (osv-scanner 2.7.1)

**In the APK: none**, before and after the upgrade from Ktor 3.0.3 to 3.6.3 (which brings OkHttp 4.12.0 to 5.x).

**In the build tools: 11**, in versions that are not in the APK. Nearly all come with the Android Gradle plugin 9.5.0
and the other Gradle plugins, so they go when those plugins are upgraded; their versions are not forced here, because the
plugins are tested with the versions they ask for.

| Library | Version | Severity (highest) | Fixed in |
|---|---|---|---|
| org.bouncycastle:bcprov-jdk18on | 1.80.2 | 9.3, 8.7 | 1.85 |
| org.bouncycastle:bcpkix-jdk18on | 1.80.2 | 6.3 | 1.84 |
| com.google.guava:guava | 33.4.0-jre, 28.1-android | 8.2 | 33.7.2 |
| org.bitbucket.b_c:jose4j | 0.9.5 | 7.5 | 0.9.6 |
| org.jdom:jdom2 | 2.0.6 | 7.5 | 2.0.6.1 |
| org.apache.commons:commons-lang3 | 3.16.0 | 6.5 | 3.18.0 |
| org.apache.httpcomponents:httpclient | 4.5.6 | 5.3 | 4.5.13 |

**What the scan cannot see:** native code. llama.cpp and whisper.cpp are compiled from source, and Tesseract and
Leptonica come inside `tesseract4android`; osv.dev has no Maven entry for what is inside them. A result of "none" is also
only as complete as osv.dev on that day, so run it again before a release.
