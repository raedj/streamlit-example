# Benchmark (ENG-19, MOT-06)

Startup and frame timing, and the baseline profile, measured on a device or emulator. Nothing here is part of the
everyday build: the module and the app's benchmark build exist only with `-Ppolyglot.benchmark=true`.

Before the first run, open the app once on the device and finish the setup: the journeys start on the home
screen. Use a device without a lock screen. Leaving the APKs installed keeps the app's data
(and so the finished setup) for the next run. Run from Git Bash with JDK 17:

    ./gradlew.bat -Ppolyglot.android=true -Ppolyglot.benchmark=true \
        -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true :benchmark:connectedBenchmarkAndroidTest \
        -Pandroid.testInstrumentationRunnerArguments.class=com.polyglot.academy.benchmark.StartupBenchmark

- `StartupBenchmark`: cold start without compilation and with the shipped baseline profile (target: 15% faster).
- `FrameBenchmark`: frame timing on home, learn, practice and me (budget: jank <= 5%, P90 <= 12 ms).
- `BaselineProfileGenerator`: writes `*-baseline-prof.txt` under `benchmark/build/outputs/connected_android_test_additional_output`.
  Copy it to `androidApp/src/main/baseline-prof.txt` and rebuild.

Results are in `benchmark/build/outputs/connected_android_test_additional_output/**/*-benchmarkData.json`.
`tools/perf_budget.py --frames <that file>` compares them with `docs/PERF_BUDGET.json`. On an emulator Macrobenchmark
refuses to measure unless `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`
is added; such numbers are only comparable with the same emulator. The budget is meant for a real phone.
