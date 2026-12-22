# Release Readiness Report — 2026-12-18

> **Superseded on 2026-12-22** by `advisory-board/18-PRODUCTION-READINESS-CHECKLIST.md`, which is kept up to date. This file describes 2026-12-18.

**Verdict: NOT READY FOR PUBLIC RELEASE.** The app builds and runs, but its voice and on-device AI features have not been checked on a real phone, there is no signing key, and the owner has not decided whether to publish (ADVISORY_BOARD REC-024).

Test and artifact numbers below come from `tools/state_report.py` (see `docs/PROJECT_STATE.json`). The earlier version of this report (2026-10-25, "no APK has been built") is out of date.

| Area | State |
|---|---|
| Automated tests | 414 pass, 0 fail (core 272, data 71, ui 56, uicore 15), last full build 2026-12-18 (Part 22) |
| UI | ≈45 screens in EN/AR, run on the desktop by 49 UI flow tests (incl. a screen-reader naming check on 45 screens) and by hand on an Android 15 emulator; phone, tablet and desktop layouts |
| Android build | Debug APK builds (≈67 MB). Release APK with R8 builds unsigned (≈36 MB) |
| Signing | Not configured (B-06) |
| On a real phone | Speech recognition with the phone engine works (owner report, K-31). Everything else on the device list is unchecked: `docs/DEVICE_CHECKLIST_AR.md` |
| Open defects | K-34: Gemini does not connect from the owner's phone |
| Accessibility | Contrast and element names checked automatically; TalkBack not run on a device |
| Performance | Not measured on a phone (K-30, K-33). APK size and dex method budget checked after each build by `tools/perf_budget.py` (REC-025); cold start: `docs/DEVICE_CHECKLIST_AR.md` 1.6 |
| Privacy | Enforced and tested in code; no third-party SDKs; no hosted privacy policy yet |
| Content | Checked by two AI models from different companies; not reviewed by a native speaker, and labelled so in the app |

## Exit criteria still to meet
1. Owner runs `docs/DEVICE_CHECKLIST_AR.md` on a phone; every failure becomes a task (REC-001).
2. Fix K-34 (REC-003).
3. Owner decides personal use or publishing (REC-024). If publishing: signing key, hosted privacy policy, Play account and closed test.
4. Measure cold start, memory and the local model's speed on the phone (REC-014, REC-025).
5. Produce and install a signed release build.
