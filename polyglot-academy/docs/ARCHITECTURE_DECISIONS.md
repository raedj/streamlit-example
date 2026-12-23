# Architecture Decision Records

## ADR-001 Kotlin Multiplatform with an Android target and a JVM desktop target
**Context:** The product is an Android app. The authoring environment cannot reach Google Maven,
so neither AGP nor AndroidX can be resolved, and no emulator is available.
**Decision:** Put all logic and UI in KMP modules with `androidTarget()` (enabled by
`-Ppolyglot.android=true`) and a `jvm("desktop")` target that builds from Maven Central only.
**Consequences:** Logic and data can be compiled and tested now; the Android target is unverified
until built where Google Maven is reachable. The desktop target doubles as a verification harness.

## ADR-002 Compose Multiplatform and Kotlin versions (now CMP 1.12.2, Kotlin 2.4.21, AGP 9.5.0, Gradle 9.8.2)
**Current versions** are in `gradle/libs.versions.toml`; the text below keeps the history (the first choice was
CMP 1.7.3 with Kotlin 2.1.21).
**Decision:** CMP 1.7.3 is the newest line whose *compile-time* desktop artifacts resolve from
Maven Central. Kotlin 2.1.21 matches it. **Note:** at *runtime* every CMP release still needs
`androidx.collection` and `androidx.lifecycle`, which are Google-only — so the UI could be
compiled but not executed here. Upgrade to current CMP/Kotlin once Google Maven is available.
**Update 2026-10-30:** Google Maven is reachable now. Upgraded to Kotlin 2.2.21, CMP 1.9.3,
AGP 8.13.2, coroutines 1.10.2, serialization 1.9.0 and kotlinx-datetime 0.7.1 (Material3 1.9 on desktop
requires it; `kotlinx.datetime.Instant` moved to `kotlin.time.Instant`), keeping Gradle 8.14.3. The newest lines
(Kotlin 2.4, CMP 1.12, AGP 9) need Gradle 9 and a new Android plugin setup and were left for a
separate step. One visible change after the upgrade: the selected bottom-bar label took a new
default colour, now set explicitly.
**Update 2026-10-31:** second step to Gradle 9.8.2, Kotlin 2.4.21, CMP 1.12.2, AGP 9.5.0,
coroutines 1.11.0 and serialization 1.12.0. The shared modules moved from `com.android.library` +
`androidTarget()` to `com.android.kotlin.multiplatform.library` (configured in
`gradle/android-library.gradle` under `kotlin { android { } }`), and the app uses AGP's built-in
Kotlin instead of the Kotlin Android plugin; no transition flags are left. compileSdk is 37 because
the Compose 1.12 AndroidX libraries require it; targetSdk stayed 35 until 2026-12-22 (36 since, NEW-07), so runtime behaviour on newer
Android versions is unchanged.

## ADR-003 SQLDelight instead of Room
**Decision:** SQLDelight 2.0.2 (Maven Central, multiplatform) with explicit `.sqm` migrations
verified at build time. Room is Google-Maven-only and KSP-dependent. Schema SQL avoids UPSERT
because Android API 26 ships SQLite 3.18.

## ADR-004 Manual dependency injection
**Decision:** One `AppServices` graph built in `PolyglotApplication`. Hilt needs AndroidX/KSP
and adds annotation processing to every module; the graph is small and easy to construct in
tests with fakes.

## ADR-005 Strings in Kotlin generated from a single source table
**Decision:** `ui/strings/*.strings` (KEY ¦ English ¦ Arabic) → `tools/gen_strings.py` →
`uicore/.../i18n/{Keys,EnglishStrings,ArabicStrings}.kt`. Keeps both languages aligned in one
row, works on every KMP target, and tests enforce completeness, placeholder parity and CLDR
plural counts. Android `strings.xml` is used only for system-visible text (app name, reminder).

## ADR-006 SM-2 spaced repetition with learning steps
**Decision:** SM-2 is documented, simple and deterministic. Retention figures shown to learners
are model estimates (exponential forgetting calibrated to 90 % at due time) and labelled so.
FSRS could replace it later behind the same interface.

## ADR-007 Rule-based adaptation; AI is never the only decision maker
**Decision:** Progression, difficulty and recommendations use transparent rules with reasons.
AI is used for conversation and feedback only.

## ADR-008 Offline scripted tutor
**Decision:** Without an allowed provider, conversations still work via keyword-matched
scenario beats, hints and model answers. The UI labels it "scripted, not AI".

## ADR-009 Privacy enforcement at a single point
**Decision:** Requests declare data categories; `PrivacyPolicy` + `ProviderRouter` evaluate
every candidate. Cloud fallback to a different vendor is opt-in.

## ADR-010 No bundled on-device LLM runtime (superseded)
**Superseded 2026-11-01:** llama.cpp and whisper.cpp now ship in the Android app (K-05, K-30); see `core/localai/`. The text below is kept for history.

**Decision:** Ship compatibility checks and a catalogue but no runtime (llama.cpp/MediaPipe are
not available here and would add large native binaries). A learner-run local OpenAI-compatible
server is supported instead.

## ADR-011 Original vector illustrations drawn in code
**Decision:** Tutor avatars and illustrations are drawn with Compose Canvas from specs — no
third-party artwork, no image-generation dependency, theme-aware, tiny.

## ADR-012 Inexact daily reminders
**Decision:** `AlarmManager.setInexactRepeating` avoids the exact-alarm permission and saves
battery; the receiver enforces selected days and quiet hours.

## ADR-013 No unsupported learning claims
**Decision:** The app never claims learning effects that research does not support: learning
new words while asleep, hypnosis, subliminal input, guaranteed or effortless fluency. The help
page answers the sleep question honestly (sleep helps consolidate what was practised before it).
The relaxation exercises are offered for calm before practice, not as a learning method.
`LearningClaimsTest` (uicore) fails if interface text or the relaxation module makes such a
claim. Source: ADVISORY_BOARD REC-030.

## ADR-014 Motivation without pressure
**Decision:** Points, streaks, quests and reminders encourage; they never blame or threaten. No guilt
messages, no threats of losing a streak or progress, no countdowns or urgency, no shaming. One
missed day a week does not end a streak, without using a freeze, and is not counted as a study day.
There is at most one study reminder a day, at a time the learner chooses, and all game elements can
be hidden in Settings. The patterns are in `MotivationRules` (uicore); `MotivationRulesTest`
(uicore) checks every interface text and `ReminderTextRulesTest` (ui) the Android reminder texts. The full list is in `docs/MOTIVATION_RULES_AR.md`. Source:
ADVISORY_BOARD REC-022.

## ADR-015 FSRS next to SM-2, chosen by the learner
**Decision:** `Fsrs` (core/srs) implements FSRS-4.5 from the formulas and default parameters published on the
open-spaced-repetition wiki ("The Algorithm"); no code was copied and no optimiser is included, so the parameters
are the published defaults, not fitted to the learner. Every review updates both the SM-2 state and the FSRS memory
(stability and difficulty, two nullable columns added by migration 3), so the learner can switch in Settings either
way without losing anything. Same-day learning and relearning steps keep their minutes and do not change the memory.
Items reviewed before this version start from their SM-2 state (interval as stability, ease mapped to difficulty).
SM-2 stays the default. `AlgorithmComparer` replays the learner's saved review log and scores both algorithms' recall
predictions (log loss); Settings shows the result and suggests FSRS only after 500 scored reviews with a lower error.
Retention estimates elsewhere still use the SM-2 model. Source: ADVISORY_BOARD REC-006.

## ADR-016 Lists that grow with use live in their own tables
**Context:** content reports, lesson feedback, usage counts and daily cloud use were lists inside the settings JSON,
so recording one event rewrote the whole settings document (ARC-02).
**Decision:** migration 4 (schema v5) gives each its own table; the old lists are moved out of the settings JSON on the
first start after the upgrade (`SqlStore.moveLegacyLists`) and the settings no longer carry them.
**Consequences:** one event is one row; exports and restores read and write the tables. The move is covered by
upgrade tests from v4 data. See `docs/DATABASE_SCHEMA.md`.

## ADR-017 Generated learning data in its own module (`:content`)
**Context:** `:core` held the domain, the AI code and 11 MB of generated word lists and stroke data (ARC-10), so any
change to app logic recompiled the data too.
**Decision:** the generated files (`tools/gen_wordlists.py`, `tools/gen_strokes.py`) are written into the `:content`
module (in `content/`, beside their source tables), package `com.polyglot.academy.content`. It has no dependencies;
`:core` uses it with `implementation`, so other modules do not see it.
**Not done:** a separate `:core-ai` module with Ktor as `implementation`. `AppServices` takes an `HttpClient` in its
public constructor, so Ktor stays an `api` dependency of `:core` until that constructor changes.
