# Visual Asset Register

All assets are original and drawn in code (no bitmaps, no third-party artwork, no generated
images). Source: `ui/.../designsystem/Illustrations.kt` unless noted.

| Asset | Purpose | Scaling | Accessibility | Theme | Source |
|---|---|---|---|---|---|
| `TutorAvatar` ×11 (from `AvatarSpec`; redrawn 2026-12-22, ART-10) | Tutor portraits: shaped face, ears, nose and eyebrows, 7 hairstyles and the headscarf Aisyah wears (2026-12-23); idle/listening ring/thinking dots/speaking mouth | Vector, any size (56–120 dp used) | `TUTOR_AVATAR_DESC` content description | Uses accent + theme surface | Original, this repo |
| `HeroIllustration` WELCOME | Onboarding/new learner: speech bubbles "Aa ع 中 Ñ" | Vector | Generic "Illustration" description | Theme colours | Original |
| REVIEW_DONE / SUCCESS | Star + arc for completion states | Vector | ″ | ″ | Original |
| EMPTY_LIBRARY | Stacked documents | Vector | ″ | ″ | Original |
| PRIVACY | Shield with lock | Vector | ″ | ″ | Original |
| OFFLINE / ERROR | Cloud with slash / alert disc | Vector | ″ | ″ | Original |
| MICROPHONE | Voice intro | Vector | ″ | ″ | Original |
| PLAN / ANALYTICS_EMPTY / RELAX | Plan grid, faded bars, concentric circles | Vector | ″ | ″ | Original |
| `AchievementBadge` | Medal with glyph | Vector | Achievement name | Accent / disabled | Original |
| Launcher icon `res/drawable/ic_launcher.xml` | App icon (two speech bubbles) | Vector drawable | n/a | Fixed brand colours | Original |
| Learning icons (8, `PolyIcons.kt`) | Reviews, tones, stroke writing, AI, mistakes, speaking path, rest day, languages | Vector | Same as Material Icons | Tinted by theme | Original, drawn in code for this app |
| Material Icons (exact copies of those in use, `PolyIcons.kt`) | Action icons | Vector | Content descriptions on meaningful icons | Tinted by theme | Apache-2.0 (Google), copied from version 1.7.3 |
| Stroke-order animation (`StrokeOrderPlayer`, `drawStrokeOrder`) | Chinese stroke order on word pages and in writing practice | Vector, drawn in code from stroke medians | Content description with character and stroke count; no animation with reduced motion | Theme colours | Code original; data from Make Me a Hanzi, Arphic Public License (content/hanzi) |
| Font `res/font/noto_nastaliq_urdu.ttf` | Urdu learning content in Nastaliq (Android) | Variable font | Text stays selectable/readable by screen readers | Theme text colours | SIL OFL 1.1, Noto Project (see CONTENT_SOURCES.md) |

Not yet provided: adaptive-icon foreground/background layers and Play Store artwork; vocabulary
images; cultural-context illustrations.
