# 02 — مراجعة هندسة البرمجيات والبنية التقنية

**المستشار:** كبير مهندسي البرمجيات (Chief Software Architect)، المستشار الأول في المجلس الاستشاري الثاني.
**التاريخ:** 2026-12-18. **الوضع:** ADVISORY_MODE (توصيات فقط، لم يُعدَّل أي ملف من ملفات المشروع).
**حالة المشروع:** Existing Project Enhancement، والهدف Production Readiness لتجربة على هاتف حقيقي.

**طريقة العمل:** قرأتُ الكود مباشرة (Read/Grep) ولم أشغّل Gradle. لكل نتيجة دليل بصيغة `file:line`. وأستعمل وسمين:
- **[متحقّق]**: قرأته في الكود، أو له اختبار موجود.
- **[غير متحقّق]**: يحتاج تشغيلًا على جهاز أو قياسًا وقت التشغيل.

لم أكرّر توصيات المجلس السابق (REC-001..035). وحيث تتقاطع نتيجة معها أذكر رقمها.

---

## 1. الوضع الحالي

| البند | القيمة | الدليل |
|---|---|---|
| المنصّات | Android (minSdk 26، targetSdk 35، compileSdk 37) + سطح مكتب JVM للتحقق فقط | `androidApp/build.gradle.kts:12-20`، `desktopApp/.../Main.kt:17-19` |
| التقنيات | Kotlin 2.4.21، CMP 1.12.2، AGP 9.5.0، Gradle 9.8، SQLDelight 2.0.2، Ktor 3.0.3 | `gradle/libs.versions.toml:4-23` |
| الوحدات | `core` ← `data` / `uicore` ← `ui` ← `androidApp` / `desktopApp` | `settings.gradle.kts:28-33`، `ui/build.gradle.kts:24-25` |
| حجم الكود | `core` نحو 96 ألف سطر في 281 ملفًا، **منها 71,364 سطرًا محتوى مولَّد** (قوائم الكلمات وبيانات الخطوط)؛ `ui` نحو 13.5 ألف؛ `uicore` نحو 6 آلاف (نصوص)؛ `data` نحو 2.4 ألف | عدٌّ مباشر لملفات `*/generated/*.kt` |
| حقن الاعتماديات | يدوي، في رسم واحد `AppServices` | `core/.../service/AppServices.kt:62-146`، ADR-004 |
| قاعدة البيانات | SQLite عبر SQLDelight، الإصدار 3، ترحيلات `1..3.sqm` مع لقطات `1..3.db` و`verifyMigrations` | `data/build.gradle.kts:42-43`، `data/src/commonMain/sqldelight/migrations/` |
| الذكاء الاصطناعي | 13 مزوّدًا (11 سحابيًا عبر HTTP، وخادم محلي، وllama.cpp على الجهاز)، وموجّه واحد يطبّق سياسة الخصوصية، وإعادة محاولة مع بديل | `core/.../ai/AiModels.kt:8-17`، `ProviderRouter.kt:58-160`، `Adapters.kt:262-280` |
| مكوّنات أصلية (native) | llama.cpp v0.7.0 وwhisper.cpp مضمّنان في المستودع مع مصدرهما وبصمة SHA-256، وTesseract من JitPack | `androidApp/src/main/cpp/llama/VENDORED.txt:1-4`، `settings.gradle.kts:17-21` |
| الاختبارات | 471 اختبارًا ناجحًا في آخر بناء، منها اختبارات واجهة على سطح المكتب | `docs/PROJECT_STATE.json:64-65`، `ui/src/desktopTest/.../UiFlowTest.kt` |
| CI | **غير موجود**: لا يوجد مجلد `.github/workflows` | فحص جذر المستودع |
| الجهاز الحقيقي | لم يُجرَّب شيء على هاتف بعد | REC-001، `docs/DEVICE_CHECKLIST_AR.md` |

---

## 2. نقاط القوة [متحقّق]

1. **فصل المنصّة عن المنطق فصلًا نظيفًا.** واجهة `PlatformServices` لها قيم افتراضية آمنة لكل قدرة اختيارية (نموذج محلي، OCR، تفريغ صوتي، ويدجت). لذلك تعمل نسخة سطح المكتب والاختبارات بلا محاكاة ثقيلة (`AppServices.kt:28-60`).
2. **حقن يدوي بسيط وقابل للاختبار.** كل خدمة تأخذ اعتمادياتها في المُنشئ، ويمكن استبدال المصانع في الاختبار (`providerFactory` و`assessorFactory` و`realtimeTransport` و`syncRemoteFactory` في `AppServices.kt:68-71`). قرار Hilt في ADR-004 كان صائبًا لهذا الحجم.
3. **الخصوصية في نقطة واحدة.** كل `ChatRequest` يعلن فئات بياناته، و`ProviderRouter.evaluate` يطبّق `PrivacyPolicy` قبل أي اتصال بالشبكة (`ProviderRouter.kt:87-107`، ADR-009).
4. **ترحيلات قاعدة البيانات يتحقق منها البناء.** `verifyMigrations=true` مع لقطات المخطط لكل إصدار (`data/build.gradle.kts:42-43`). المخطط يتجنّب UPSERT لأن SQLite في API 26 قديم (ADR-003).
5. **تنزيل النماذج آمن.** يُتحقق من الحجم ومن SHA-256 قبل استبدال الملف (`ModelDownload.kt:24-38`). ويُستدعى llama.cpp خلف `Mutex` (`LlamaRuntime.kt:32`).
6. **المفاتيح في Android Keystore** بتشفير AES-256-GCM، ومستبعدة من النسخ الاحتياطي (`AndroidPlatformServices.kt:262-300`، `res/xml/backup_rules.xml:7-9`).
7. **مصادر الاعتماديات مقيّدة.** يُسمح بـ JitPack لمجموعة Tesseract وحدها (`settings.gradle.kts:17-21`)، والمكوّنات المضمّنة موثّقة المصدر.
8. **الحالة في الواجهة صريحة.** `Load.Loading/Ready/Failed`، ويعمل `rememberLoader` على `Dispatchers.Default` (`AppScope.kt:73-101`). ويُحفظ مكدّس التنقّل عبر موت العملية (`Navigation.kt:21-26`).
9. **ميزانية الأداء آلية.** `tools/perf_budget.py` و`docs/PERF_BUDGET.json` (من REC-025).

---

## 3. نقاط الضعف

1. **`AppSettings` يتحوّل إلى مخزن أحداث.** صارت قوائم متنامية تعيش في كائن JSON واحد داخل `kv_store`: `lessonFeedback` (حتى 500 عنصر)، و`contentReports`، و`usageLog` اليومي، و`cloudBudget` اليومي (`core/.../model/User.kt:134-142`)، و`retentionChecks` في الملف الشخصي (`User.kt:62`). كل كتابة تعيد كتابة الكائن كله وتعيد فكّه وتطلق `Flow` الإعدادات من جديد. ويحدث ذلك بعد كل ردّ سحابي (`ProviderService.kt:106`)، وعند فتح كل شاشة إذا كان سجل الاستخدام مفعّلًا (`UsageLogService.kt:34`، `RouteContent.kt:46`).
2. **فشل فكّ JSON يُخفى بصمت.** `decodeOr` يرجع إلى القيم الافتراضية (`SqlStore.kt:107`)، ثم يكتب `updateSettings` النسخة الافتراضية فوق المخزَّنة (`SqlStore.kt:121-125`). النتيجة فقدان دائم لكل الإعدادات واختيارات المزوّدين وFSRS والتقييمات إذا تعذّر فكّ حقل واحد، مثل قيمة enum حُذفت.
3. **الواجهة تتجاوز طبقة الخدمات.** فيها 78 استدعاءً مباشرًا لـ `services.store.*` داخل `ui/feature`. مثال يسبّب خللًا وظيفيًا: `WordCheck.kt:69` يحفظ التقييم مباشرة، فلا يُستدعى `achievements.evaluateAssessment()` الموجود في المسار الرسمي (`AssessmentService.kt:27-28`).
4. **إعادة تركيب الجذر عند كل كتابة للإعدادات.** يُنشأ `AppScope` جديدًا في كل تركيب دون `remember` (`PolyglotApp.kt:73`)، ويُمرَّر عبر `staticCompositionLocalOf` (`AppScope.kt:71`). فأي تغيّر في `AppSettings`، وإن كان عدّاد ميزانية، يعيد تركيب الشجرة كلها. **[الأثر على الأداء غير متحقّق، والآلية متحقّقة]**
5. **اقتران زمني مخفي في طبقة الذكاء الاصطناعي.** المزوّدون يقرأون إعداداتهم من `cachedConfigs`، وهو متغيّر يُحدَّث أثرًا جانبيًا لاستدعاء `routingContext()` (`ProviderService.kt:42-45,64,88,133`؛ `Adapters.kt:28`). وتحديث العدّادات قراءة ثم كتابة خارج أي معاملة (`ProviderService.kt:101-103`).
6. **`core` وحدة ضخمة متعدّدة المسؤوليات.** فيها المجال والخدمات والذكاء الاصطناعي (Ktor) والمحتوى المولَّد معًا. وتعرض `api(libs.ktor.client.core)` لكل الوحدات (`core/build.gradle.kts:27`)، فلا شيء يمنع المجال من استيراد Ktor.
7. **قراءات للتاريخ كاملًا بلا حدّ.** `attemptsForLanguage` بلا LIMIT (`Progress.sq:88-89`)، وتستعمله الصفحة الرئيسية مرتين (`DashboardService.kt:73,130`) ومعه `GamificationService.kt:28`. وطابور المراجعة يحمّل كل الحالات ثم يرشّحها في الذاكرة (`ReviewService.kt:54,72`)، مع أن الفهرس `review_state_lang_due` موجود ولا يُستعمل (`Review.sq:17`). وجدول `review_log` بلا فهرس على `(language, reviewed_at)` رغم الاستعلام به (`Review.sq:29,49`).
8. **لا CI، والمستودع البعيد غير مناسب.** `origin` يشير إلى `github.com/raedj/streamlit-example`، وفي جذر git ملفّا قالب Streamlit (`streamlit_app.py` و`requirements.txt`) وملف zip غير متتبَّع حجمه 29.8 MB. وصاحب المشروع بلا مراجع بشري، فلا توجد بوابة آلية تمنع دمج كسر.

---

## 4. الوظائف الناقصة

| الوظيفة | الحالة | الدليل |
|---|---|---|
| بثّ ردود الذكاء الاصطناعي (streaming) | غير منفّذة: `AiProvider.complete` يُرجع الرد كاملًا | `AiModels.kt:111-117`؛ ردّ المعلّم على الجهاز استغرق نحو 5 دقائق على المحاكي (K-33) |
| سجل أعطال محلي (crash journal) | غير منفّذ: لا يوجد `UncaughtExceptionHandler` في أي وحدة | Grep على `androidApp` و`core` و`ui` |
| حزم Android حسب المعمارية (ABI splits / AAB) | غير منفّذة، وAPK الإصدار يحمل ثلاث معماريات | `androidApp/build.gradle.kts:26`، `PERF_BUDGET.json:13-16` |
| استعلامات SQL للطابور والعدّ | ناقصة، والترشيح في Kotlin | `ReviewService.kt:54,72` |
| دمج المزامنة سجلًا بسجل | معلّق ضمن REC-034 | `SyncService.kt:90,124` (تصدير الحالة كاملة) |
| iOS | خارج النطاق الآن (K-22) | — |

---

## 5. الأخطاء المكتشفة

| # | الخطأ | الدليل | الخطورة |
|---|---|---|---|
| B-1 | **عدم تطابق الموجّه والمحلّل مع المزوّد الفعلي.** نوع الموجّه (كامل JSON أو مختصر) ونوع المحلّل يُختاران من `s.engine`، أي من المسار الذي تقرّر في بداية المحادثة، لا من المزوّد الذي أجاب فعلًا. الموجّه يضيف النماذج المحلية بديلًا دائمًا (`ProviderRouter.kt:81`). فإذا فشل المزوّد السحابي ونجح النموذج على الجهاز، يتلقّى النموذج الصغير الموجّه الكامل و16 دورًا، ويُحلَّل ردّه كـ JSON. | `ConversationController.kt:285,286,289,293-294` | متوسطة إلى عالية [متحقّق في الكود، وأثره على الجهاز غير متحقّق] |
| B-2 | اختبار الكلمات لا يقيّم الإنجازات بعد الحفظ | `WordCheck.kt:69` مقابل `AssessmentService.kt:27-28` | منخفضة |
| B-3 | `failures.last()` يرمي `NoSuchElementException` إذا كان المزوّد الموجَّه إليه غير موجود في الخريطة | `ProviderRouter.kt:142,159` | منخفضة (احتمالها ضعيف في الإنتاج) |
| B-4 | ملف النسخ الاحتياطي يُكتب عند بدء العملية أو عند تبديل الخيار فقط (`distinctUntilChanged`)، فيبقى قديمًا طوال الجلسة، وAuto Backup ينسخ هذه النسخة القديمة | `PolyglotApplication.kt:33-35`، `data_extraction_rules.xml:6-7` | متوسطة [سلوك Auto Backup على الجهاز غير متحقّق] |
| B-5 | زيادة `requestCount` غير ذرّية، فقد تضيع زيادة عند طلبين متزامنين | `ProviderService.kt:101-103` | منخفضة |
| B-6 | تعليق KDoc في غير موضعه: وصف `aiRoutePreferences` فوق `reviewAlgorithm` | `User.kt` (حول السطرين 127-130) | تجميلية |

---

## 6. فرص التحسين

- **حجم التنزيل.** ملفات tessdata للغات المجمّدة (ara 1.4 + fra 1.1 + spa 2.3 + tur 4.5 + urd 1.4 ≈ **10.8 MB**) من أصل 21.5 MB أصول (`androidApp/src/main/assets/tessdata/`). والمكتبات الأصلية 34.8 MB لثلاث معماريات، منها x86_64 التي لا تخدم الهواتف (`PERF_BUDGET.json:13-16`). نسخة التجربة لا تحتاج أيًّا من ذلك.
- **المحتوى بوصفه كودًا.** 74% من أسطر `core` محتوى مولَّد. اللغات الخمس المجمّدة (REC-031) تُترجَم وتُشحن في كل بناء، وأي تصحيح في المحتوى يتطلّب إصدار التطبيق.
- **إدخال/إخراج الإعدادات.** كل تغيير في `kv_store` يُبلغ كل استعلامات الجدول، فتُعاد قراءة الملف الشخصي والإعدادات والقصص وفكّها كلها (`SqlStore.kt:102-105,393`)، لأن القصص أيضًا كائن JSON واحد (`SqlStore.kt:390-400`).
- **انحراف الوثائق.** عنوان ADR-002 ما زال «CMP 1.7.3 وKotlin 2.1.21» (`ARCHITECTURE_DECISIONS.md:11`). وفي `DATABASE_SCHEMA.md:3-4` أن الترحيل هو `1.sqm` واللقطة `1.db` فقط، والواقع ثلاثة لكلٍّ منهما. هذا امتداد لـ REC-002.

---

## 7. المخاطر

| الخطر | الاحتمال | الأثر | ملاحظات |
|---|---|---|---|
| فقدان إعدادات المتعلّم عند تغيّر النموذج (B-2 في نقاط الضعف) | متوسط ويزيد مع كل ميزة تُضاف إلى `AppSettings` | عالٍ | الإعدادات تحمل الآن بيانات تجربة (تقييمات، تقارير محتوى) لا تُعوَّض |
| ظهور مشاكل الأداء على هاتف ضعيف | متوسط | متوسط | **[غير متحقّق]**: يُقاس ضمن REC-001 |
| كسر غير مكتشف بلا CI ولا مراجع بشري | عالٍ | عالٍ | كل الأجزاء 22-37 دُمجت بالاعتماد على تشغيل يدوي للاختبارات |
| دفع الكود إلى مستودع Streamlit عام أو خاطئ | منخفض إلى متوسط | عالٍ (خصوصية وملكية) | يُتحقق من رؤية المستودع البعيد |
| تقادم llama.cpp المضمّن | مؤكّد مع الوقت | متوسط | التحديث يدوي، والنماذج الأحدث قد تحتاج إصدارًا أحدث |
| مكتبة الأيقونات مجمّدة عند 1.7.3 | مؤكّد | منخفض | `libs.versions.toml:9-10` |

---

## 8. الحلول المقترحة (التكلفة والأثر)

| الحل | التكلفة | التعقيد | الأثر المتوقع |
|---|---|---|---|
| نقل القوائم المتنامية من `AppSettings` إلى جداول (ترحيل 4) | 2-3 أيام | متوسط | حماية البيانات، وكتابات أصغر، وتصدير أوضح |
| فكّ تسامحي مع حفظ نسخة من JSON التالف | 0.5 يوم | منخفض | يمنع فقدان البيانات الصامت |
| اختيار الموجّه والمحلّل حسب المزوّد الفعلي | 1 يوم | منخفض إلى متوسط | يصحّح سلوك البديل ويحمي زمن الردّ على الجهاز |
| CI + مستودع مستقل | 0.5-1 يوم | منخفض | بوابة جودة آلية تعوّض غياب المراجع البشري |
| AAB أو ABI splits، ونسخة تجربة بلا أصول اللغات المجمّدة | 0.5-1 يوم | منخفض | التنزيل ينخفض نحو 40-55% [يُقاس بـ perf_budget] |
| حاملات حالة للشاشات، ومنع `services.store` في الواجهة | 3-5 أيام، تدريجيًا | متوسط | فصل أوضح، وإصلاح B-2، واختبار أسهل |
| فصل `:content` و`:core-ai` | 2-3 أيام | متوسط | بناء أسرع، وحدود مفروضة، وتغليف حسب النسخة |
| استعلامات SQL مفهرسة للطابور والعدّ ولوحة المتابعة | 1-2 يوم | منخفض إلى متوسط | ثبات زمن الرئيسية مع نمو التاريخ |
| بثّ الردود (streaming) | 3-5 أيام | متوسط إلى عالٍ | الإحساس بالسرعة يتغيّر جذريًا، خاصة على الجهاز |
| سجل أعطال محلي يُنسخ يدويًا | 0.5-1 يوم | منخفض | يجعل جولة الهاتف (REC-001) قابلة للتشخيص |

---

## 9. مخطط البنية (Architecture)

```mermaid
flowchart TB
  subgraph Apps["التطبيقات"]
    AA["androidApp<br/>MainActivity, PolyglotApplication<br/>AndroidPlatformServices, KeystoreSecretStore<br/>LlamaRuntime, WhisperTranscriber, TesseractOcr<br/>AutoSyncJob, Reminders, StudyWidget"]
    DA["desktopApp<br/>JVM verification harness"]
  end
  subgraph UI["ui (Compose Multiplatform)"]
    APP["app: PolyglotApp, AppScope, RouteContent"]
    FEAT["feature/*: home, learn, lesson, practice,<br/>tutor, progress, settings, me ..."]
    DS["designsystem"]
    DPLAT["platform (desktop)"]
  end
  subgraph UIC["uicore (no Compose)"]
    I18N["i18n: Keys, Arabic/English strings"]
    ROUTES["navigation: Routes"]
  end
  subgraph DATA["data"]
    SQL["SqlStore : LearningStore"]
    SQD[".sq + migrations 1..3"]
  end
  subgraph CORE["core (96k lines)"]
    SVC["service: AppServices + 27 services<br/>ConversationController"]
    DOM["domain: model, srs, learning, assessment,<br/>planner, analytics, tutor, speech, mandarin"]
    AI["ai: ProviderRouter, AiService, Adapters,<br/>PrivacyPolicy, CloudBudget"]
    CONT["content + wordlist/generated (71k lines)"]
    REPO["repo: interfaces LearningStore, SecretStore"]
    SYNC["sync: WebDAV, SyncCrypto"]
  end
  AA --> UI
  DA --> UI
  UI --> UIC
  UI --> DATA
  UIC --> CORE
  DATA --> CORE
  FEAT -- "78 direct calls (bypass)" -.-> REPO
  FEAT --> SVC
  SVC --> DOM
  SVC --> AI
  SVC --> REPO
  SVC --> CONT
  SQL -. implements .-> REPO
  AA -. implements .-> PS["PlatformServices"]
  PS --- SVC
```

**المقترح بعد التنفيذ:** تُفصل `content` (المحتوى المولَّد والمناهج) في وحدة مستقلة، وكذلك `core-ai` (`ai` و`localai` و`realtime` مع Ktor). تبقى `core` للمجال والخدمات فقط، ولا تعتمد `feature/*` إلا على حاملات الحالة والخدمات.

## 10. مخطط تدفّق البيانات والتكامل

```mermaid
sequenceDiagram
  autonumber
  participant UI as Compose screen
  participant CC as ConversationController
  participant PS as ProviderService
  participant R as ProviderRouter + PrivacyPolicy
  participant AS as AiService
  participant P as Provider (Cloud / LocalServer / OnDevice)
  participant ST as SqlStore (SQLite)
  participant SEC as SecretStore (Keystore)
  UI->>CC: sendText(text)
  CC->>ST: addTurn(learner)
  CC->>PS: execute(CHAT, ChatRequest)
  PS->>ST: configs.current(), currentSettings()
  PS->>SEC: get(api key) per provider
  PS->>R: route(capability, dataCategories, ctx)
  R-->>PS: ordered [preferred, local fallbacks, cloud if allowed]
  PS->>AS: execute(ordered)
  loop each provider, retries with backoff
    AS->>P: complete(request)
    P-->>AS: ChatResponse or AiError
  end
  AS-->>PS: Success(providerId) / Failure
  PS->>ST: save provider counters + rewrite whole AppSettings (cloudBudget)
  ST-->>UI: settings Flow emits, root recomposes
  PS-->>CC: outcome
  Note over CC: parser chosen from s.engine, not response.providerId (B-1)
  CC->>ST: addTurn(tutor)
  CC-->>UI: StateFlow<ConversationState>
  alt no provider / failure
    CC->>CC: OfflineTutorEngine (scripted)
  end
```

---

## 11. التقنيات والمكتبات

| المكتبة | الإصدار | سبب وجودها | الحكم |
|---|---|---|---|
| Kotlin Multiplatform | 2.4.21 | كود مشترك بين Android وسطح المكتب، وiOS ممكن لاحقًا | يُبقى |
| Compose Multiplatform + Material3 | 1.12.2 / 1.9.0 | واجهة واحدة لكل المنصّات | يُبقى |
| material-icons-extended | 1.7.3 (مجمّدة) | الأيقونات | يُستبدل تدريجيًا بنسخ نحو 78 أيقونة مستعملة إلى `ImageVector` محلية، لأن المكتبة لن تُحدَّث |
| kotlinx.coroutines / serialization / datetime | 1.11 / 1.12 / 0.7.1 | التزامن، وJSON، والتواريخ | يُبقى |
| Ktor client + OkHttp | 3.0.3 | استدعاءات المزوّدين وWebDAV وRealtime | يُبقى؛ يُراجَع آخر إصدار في خط 3.x **[غير متحقّق]** |
| SQLDelight | 2.0.2 | قاعدة بيانات متعدّدة المنصّات بترحيلات مُتحقَّق منها | يُبقى؛ يُقيَّم خط 2.1.x **[غير متحقّق]** |
| AndroidX activity/core/work | 1.9.3 / 1.15.0 / 2.10.0 | دورة حياة Android والمهام الخلفية | `work-runtime` معرّف في الكتالوج، والمزامنة تستعمل JobScheduler (`AutoSyncJob.kt`)؛ يُحذف التعريف أو يُستعمل |
| Tesseract4Android | 4.9.0 | OCR على الجهاز | يُبقى؛ تُقلَّص ملفات tessdata حسب النسخة |
| llama.cpp (مضمَّن) | v0.7.0 | محادثة على الجهاز | يُبقى؛ تُوثَّق سياسة تحديث كل ربع سنة |
| whisper.cpp (مضمَّن) | مع ggml الخاص بـ llama | تفريغ صوتي على الجهاز | يُبقى |
| JUnit4 / kotlin-test / ktor-mock / compose-ui-test | — | الاختبارات | يُبقى |
| **مقترح:** detekt أو Konsist | — | قواعد معمارية آلية، مثل منع `services.store` في `ui/feature` ومنع Ktor في المجال | يُضاف، لأنه يعوّض غياب المراجع البشري |
| **مقترح:** GitHub Actions | — | `./gradlew check` + `tools/state_report.py` + `tools/perf_budget.py` | يُضاف |

**التكلفة التشغيلية:** لا خادم ولا تكلفة ثابتة. تكلفة السحابة على مفتاح المتعلّم نفسه، ومقيّدة بـ `CloudBudget` (REC-016). أما التكلفة الحقيقية فهي الصيانة: نسختان أصليتان مضمّنتان، وثلاث عشرة واجهة API لمزوّدين خارجيين تتغيّر نماذجها (K-03).

---

## 12. الملفات والمكوّنات المطلوب تعديلها

| الملف | التعديل | التوصية |
|---|---|---|
| `data/src/commonMain/sqldelight/migrations/4.sqm` (جديد) + `databases/4.db` | جداول `lesson_feedback` و`content_report` و`usage_day` و`cloud_usage_day` و`retention_check`، وفهرس `review_log(language, reviewed_at)` | ARC-02، ARC-09 |
| `data/.../SqlStore.kt` | فكّ تسامحي، وحفظ النسخة التالفة، وترحيل القوائم من JSON مرة واحدة، و`EXPORT_VERSION=3`، واستعلامات الطابور | ARC-02، ARC-03، ARC-09 |
| `core/.../model/User.kt` | إزالة القوائم المتنامية من `AppSettings` و`LearnerProfile` بعد الترحيل | ARC-02 |
| `core/.../repo/Repositories.kt` | مستودعات جديدة (`FeedbackRepository` وغيرها)، و`ProviderConfigRepository.update(id, transform)` | ARC-02، ARC-06 |
| `core/.../service/ConversationController.kt` | اختيار الموجّه والمحلّل حسب `response.providerId` | ARC-01 |
| `core/.../ai/ProviderRouter.kt` (AiService) | `requestFor: (ProviderId) -> ChatRequest`، وحماية `failures.last()` | ARC-01، ARC-07 |
| `core/.../service/ProviderService.kt` | لقطة إعدادات صريحة بدل `cachedConfigs`، وتحديث ذرّي | ARC-06 |
| `ui/.../app/PolyglotApp.kt`، `AppScope.kt` | `remember` لـ `AppScope`، وتمرير شرائح الإعدادات المطلوبة فقط | ARC-04 |
| `ui/.../feature/assessment/WordCheck.kt` وغيره | المرور عبر الخدمات | ARC-05 |
| `androidApp/build.gradle.kts` | `bundle { abi }` أو `splits`، ونكهة trial تستبعد الأصول المجمّدة وx86_64 | ARC-08 |
| `androidApp/.../PolyglotApplication.kt` | تحديث ملف النسخ الاحتياطي عند ذهاب التطبيق إلى الخلفية، وتثبيت معالج الأعطال | ARC-11، ARC-12 |
| `settings.gradle.kts` + وحدات `content` و`core-ai` جديدة | فصل الوحدات | ARC-10 |
| `.github/workflows/ci.yml` (جديد) | بوابة البناء والاختبار | ARC-13 |
| `docs/ARCHITECTURE_DECISIONS.md`، `docs/DATABASE_SCHEMA.md`، `docs/ARCHITECTURE.md` | تصحيح الانحراف، وADR-016 لنقل الإعدادات، وADR-017 للوحدات | ARC-15 |

---

## 13. جدول التوصيات

| ID | الفئة | المشكلة | الدليل (file:line) | الحل | الأولوية | الأثر | التعقيد | الملفات | الاعتماديات | المخاطر | معيار القبول |
|---|---|---|---|---|---|---|---|---|---|---|---|
| ARC-01 | تكامل AI | الموجّه والمحلّل يُختاران من المسار المتوقَّع لا من المزوّد الفعلي، فالنموذج على الجهاز قد يتلقّى الموجّه الكامل عند البديل | `ConversationController.kt:285-294`؛ `ProviderRouter.kt:81` | `AiService.execute` يأخذ `(ProviderId) -> ChatRequest`؛ ويُختار المحلّل حسب `outcome.response.providerId` | P1 | عالٍ (زمن الرد وصحة التصحيح) | منخفض إلى متوسط | `ProviderRouter.kt`، `ProviderService.kt`، `ConversationController.kt` | — | تغيير توقيع يمسّ 6 خدمات تستدعي `execute` | اختبار: سحابي وهمي يفشل، ثم بديل `ON_DEVICE` يتلقّى `compactPrompt` و6 أدوار ويُحلَّل بـ `parseCompact` |
| ARC-02 | بيانات | قوائم متنامية داخل JSON الإعدادات تُعاد كتابتها كاملة مع كل حدث | `User.kt:62,134-142`؛ `UsageLogService.kt:34`؛ `ProviderService.kt:106`؛ `LessonFeedbackService.kt:18` | ترحيل 4 بجداول مستقلة، ونقل لمرة واحدة من JSON، وتصدير v3 يقبل v2 | P1 | عالٍ (سلامة بيانات التجربة وأداء) | متوسط | `4.sqm`، `SqlStore.kt`، `Repositories.kt`، 5 خدمات | ARC-03 | خطأ في الترحيل يفقد بيانات؛ يُخفَّف باختبار ترحيل على لقطة v3 حقيقية | اختبار ترحيل 3 إلى 4 يحفظ كل العناصر؛ `AppSettings` لا يحوي قوائم؛ استعادة ملف v2 تنجح |
| ARC-03 | بيانات | فشل الفكّ يرجع إلى القيم الافتراضية ثم يكتبها فوق البيانات | `SqlStore.kt:107,116-125` | `coerceInputValues=true`؛ عند الفشل يُحفظ JSON الخام في `settings.corrupt.<ts>` ولا يُكتب فوقه إلا بعد نسخه | P1 | عالٍ | منخفض | `SqlStore.kt` | — | لا شيء يُذكر | اختبار: إعدادات بقيمة enum مجهولة تحتفظ ببقية الحقول، والنسخة الخام محفوظة |
| ARC-04 | أداء الواجهة | كل كتابة للإعدادات تعيد تركيب الشجرة كلها | `PolyglotApp.kt:47,73`؛ `AppScope.kt:61-71` | `remember(p, st)` لـ `AppScope`؛ `settings.map{ui slice}.distinctUntilChanged()` للثيم وإمكانية الوصول؛ وبعد ARC-02 تقلّ الكتابات | P2 | متوسط [غير متحقّق] | منخفض | `PolyglotApp.kt`، `AppScope.kt` | ARC-02 مستحسن | تغيّرات دقيقة في السلوك إذا اعتمدت شاشة على إعداد لم يعد يُمرَّر | عدّاد إعادة التركيب في اختبار الواجهة: كتابة `cloudBudget` لا تعيد تركيب `MainShell` |
| ARC-05 | الطبقات | الواجهة تتجاوز الخدمات (78 استدعاءً)، وفقدان تقييم الإنجازات | `WordCheck.kt:69`؛ `AssessmentService.kt:27-28`؛ `PolyglotApp.kt:46-47` | حاملات حالة لكل ميزة (presenter بسيط في `ui` أو خدمات في `core`)، وقاعدة Konsist/detekt تمنع `services.store` في `ui/feature` مع قائمة استثناءات تتقلّص | P2 | متوسط | متوسط (تدريجي) | `ui/feature/**`، `core/service/**` | ARC-13 | انحدارات في الواجهة؛ تُخفَّف باختبارات `UiFlowTest` | العدد ينخفض إلى 0 خارج الاستثناءات الموثّقة؛ WordCheck يمنح إنجاز التقييم |
| ARC-06 | تكامل AI | اقتران زمني عبر `cachedConfigs`، وعدّادات غير ذرّية | `ProviderService.kt:42-45,64,88,101-103,133`؛ `Adapters.kt:28` | تمرير `ProviderConfig` مع الطلب أو لقطة ثابتة لكل `execute`؛ `ProviderConfigRepository.update(id){}` داخل معاملة | P2 | متوسط | منخفض إلى متوسط | `ProviderService.kt`، `Adapters.kt`، `SqlStore.kt`، `Repositories.kt` | — | لمس كل المحوّلات | اختبار تزامن: 20 طلبًا متوازيًا تنتج `requestCount=20` |
| ARC-07 | صلابة | `failures.last()` على قائمة فارغة | `ProviderRouter.kt:142,159` | `failures.lastOrNull()?.second ?: AiError.NoProviderAvailable(...)` | P3 | منخفض | منخفض | `ProviderRouter.kt` | — | — | اختبار: مسار فيه مزوّد غير موجود في الخريطة يرجع Failure دون استثناء |
| ARC-08 | منصّة/تكلفة | APK الإصدار 35.9 MB بثلاث معماريات، ونحو 10.8 MB من tessdata للغات مجمّدة | `PERF_BUDGET.json:13-16`؛ `androidApp/build.gradle.kts:26`؛ `assets/tessdata/` | نكهة `trial` بـ `sourceSets` أصول خاصة (eng وchi_sim وchi_tra وmsa فقط)؛ `bundleRelease` (AAB) للمتجر، و`splits.abi` لملف التجربة المرسَل مباشرة | P1 | عالٍ (تنزيل أصغر بنحو 40-55% لهاتف التجربة) [يُقاس] | منخفض | `androidApp/build.gradle.kts`، `tools/perf_budget.py` | REC-024، REC-025 | نسيان معمارية يسبّب `UnsatisfiedLinkError`؛ يُختبر على arm64 | `perf_budget.py` يسجّل APK arm64-trial، وOCR يعمل للغات الثلاث |
| ARC-09 | قابلية التوسع | قراءات بلا حدّ وترشيح في الذاكرة، وفهرس غير مستعمل | `Progress.sq:88-89`؛ `DashboardService.kt:73,80,130`؛ `ReviewService.kt:54,72`؛ `Review.sq:17,29,49` | استعلامات `dueCount` و`dueQueue` بـ `due_at <= ? LIMIT ?`؛ تجميعات SQL للرئيسية؛ فهرس `review_log(language, reviewed_at)` في ترحيل 4 | P2 | متوسط إلى عالٍ مع الوقت | منخفض إلى متوسط | `Review.sq`، `Progress.sq`، `SqlStore.kt`، `ReviewService.kt`، `DashboardService.kt` | ARC-02 (الترحيل نفسه) | اختلاف دقيق في ترتيب الطابور؛ تُثبَّت النتائج باختبار مقارنة | قياس على سطح المكتب ببيانات اصطناعية (50 ألف محاولة و10 آلاف حالة): الرئيسية أقل من 300 ms، والنتائج مطابقة للتنفيذ القديم |
| ARC-10 | تقسيم الوحدات | `core` يجمع المجال والذكاء الاصطناعي والمحتوى المولَّد (71k سطر)، وKtor مكشوف بـ `api` | `core/build.gradle.kts:24-29`؛ `core/.../wordlist/generated/` (81 ملفًا) | وحدة `:content` (المحتوى المولَّد والمناهج) و`:core-ai` (ai وlocalai وrealtime وKtor بـ `implementation`)؛ والمحتوى المجمّد يُستبعد من نكهة trial | P2 | متوسط (بناء أسرع وحدود مفروضة) | متوسط | `settings.gradle.kts`، ملفات build الجديدة، نقل الحزم | ARC-13 | تبعيات دائرية مخفية تظهر عند الفصل | البناء ينجح، و`core` لا يعتمد على Ktor، والاختبارات الـ 471 تنجح |
| ARC-11 | تشغيل | النسخة الاحتياطية تُكتب عند الإقلاع فقط، فتبقى قديمة | `PolyglotApplication.kt:33-35` | الكتابة عند `ON_STOP` (ProcessLifecycleOwner أو `onTrimMemory`) مع debounce، أو مهمة دورية | P2 | متوسط | منخفض | `PolyglotApplication.kt`، `MainActivity.kt` | — | كتابة متكرّرة تستهلك البطارية؛ تُحدّ بمرة كل 10 دقائق | على الهاتف: يتغيّر `files/backup/learning-data.json` بعد درس ثم خروج إلى الخلفية [يحتاج جهازًا] |
| ARC-12 | تشغيل/تشخيص | لا سجل أعطال، والتجربة القادمة على هاتف بلا مراجع | لا يوجد `UncaughtExceptionHandler` | معالج يكتب آخر 5 أعطال (stack مُنقّى بـ `SecretRedactor`) في ملف خاص، مع زر «انسخ تقرير العطل» في الإعدادات على نمط `ErrorReport` | P1 | عالٍ لجولة REC-001 | منخفض | `PolyglotApplication.kt`، `ErrorReport.kt`، `Settings.kt` | REC-001، REC-003 | تسرّب بيانات في stack trace؛ يُخفَّف بالتنقية وبأن النسخ يدوي فقط | اختبار وحدة للتنقية؛ عطل مفتعل في debug يظهر في الشاشة بعد إعادة التشغيل |
| ARC-13 | عملية التطوير | لا CI، والمستودع البعيد قالب Streamlit مع ملفات غريبة في الجذر | جذر git: `streamlit_app.py` و`requirements.txt` و`git remote -v` | مستودع خاص مستقل يقرّره صاحب المشروع؛ workflow يشغّل `./gradlew check` على سطح المكتب و`tools/state_report.py` و`perf_budget.py`؛ حذف ملفات القالب | P1 | عالٍ (البوابة الوحيدة في غياب مراجع بشري) | منخفض | `.github/workflows/ci.yml`، جذر المستودع | قرار صاحب المشروع في المستودع | دقائق CI؛ بناء Android في CI يحتاج SDK (مرحلة ثانية) | كل دفع يشغّل الاختبارات، والفشل يمنع الدمج |
| ARC-14 | تجربة AI (ميزة جديدة) | لا بثّ للردود، والرد على الجهاز بطيء جدًا | `AiModels.kt:111-117`؛ K-33 | `fun stream(request): Flow<ChatDelta>` اختيارية بقيمة افتراضية تستدعي `complete`؛ تنفيذ SSE لـ OpenAI-compatible وAnthropic وGemini، وcallback للرموز في JNI llama | P2 | عالٍ في الإحساس بالسرعة | متوسط إلى عالٍ | `AiModels.kt`، `Adapters.kt`، `HttpSupport.kt`، `polyglot_llama.cpp`، `LlamaRuntime.kt`، `Conversation.kt` | ARC-01، REC-014 | تحليل JSON جزئي؛ يُبثّ النص الظاهر فقط وتُحلَّل التصحيحات في النهاية | أول رمز يظهر خلال أقل من 2 ثانية بمزوّد سحابي [يُقاس على الهاتف] |
| ARC-15 | توثيق | ADR-002 ومخطط قاعدة البيانات لا يطابقان الكود | `ARCHITECTURE_DECISIONS.md:11`؛ `DATABASE_SCHEMA.md:3-4`؛ `libs.versions.toml:4-5` | تحديث العناوين، وADR-016 (نقل القوائم إلى جداول) وADR-017 (الوحدات)؛ و`state_report.py` يكتب إصدار المخطط | P3 | منخفض إلى متوسط | منخفض | `docs/*` | REC-002 | — | لا تناقض بين الوثائق و`libs.versions.toml` و`migrations/` |
| ARC-16 | اعتماديات | أيقونات مجمّدة، وتعريف `work-runtime` غير مستعمل، ولا فحص آلي للتحديثات | `libs.versions.toml:9-10,20,49`؛ `AutoSyncJob.kt` | نسخ الأيقونات المستعملة إلى `ui/designsystem/icons`؛ حذف التعريف؛ تقرير شهري بالتحديثات في CI | P4 | منخفض | منخفض | `libs.versions.toml`، `ui/build.gradle.kts` | ARC-13 | أيقونة ناقصة؛ يكشفها البناء | البناء ينجح دون `material-icons-extended` |

**ترتيب التنفيذ المقترح:** (1) ARC-13 ثم ARC-03 ثم ARC-12، وهي سريعة وتحمي المرحلة. (2) ARC-01 ثم ARC-08 قبل جولة الهاتف (REC-001). (3) ARC-02 مع ARC-09 في ترحيل واحد. (4) ARC-04 وARC-06 وARC-05. (5) ARC-10 وARC-14 بعد نتائج قياس REC-014. (6) ARC-07 وARC-11 وARC-15 وARC-16.

---

## 14. تقييم مخاطر التغييرات المقترحة

| التغيير | ما قد ينكسر | التخفيف |
|---|---|---|
| ترحيل 4 (ARC-02/09) | بيانات المتعلّم الحالية، والاستعادة من ملفات قديمة | لقطة `4.db` مع `verifyMigrations`؛ اختبار ترحيل بلقطة v3 حقيقية من المحاكي؛ تصدير v3 يقرأ v1 وv2؛ تصدير احتياطي تلقائي قبل أول تشغيل بعد التحديث |
| توقيع `AiService` (ARC-01/06) | كل الخدمات التي تستدعي `execute` | إبقاء التوقيع القديم overload يغلّف الجديد؛ الاختبارات التكاملية الحالية في `ServicesIntegrationTest.kt` |
| فصل الوحدات (ARC-10) | البناء والتبعيات الانتقالية | فصل `:content` أولًا لأنه بلا منطق، ثم `:core-ai`؛ كل خطوة في commit مستقل |
| نكهة trial وتقسيم ABI (ARC-08) | تحميل المكتبات الأصلية وOCR | فحص على arm64 حقيقي ضمن قائمة REC-001 |
| حاملات الحالة (ARC-05) | سلوك الشاشات | شاشة واحدة لكل جزء، و`UiFlowTest` بوابةً |

---

## 15. التقييم

### هندسة البرمجيات والبنية التقنية: **72 / 100**

| المحور | الدرجة | الدليل |
|---|---|---|
| حدود الوحدات وفصل المنصّة | 16/20 | `PlatformServices` ممتاز (`AppServices.kt:28-60`)؛ لكن `core` متضخّم وKtor مكشوف بـ `api` (`core/build.gradle.kts:27`) |
| الطبقات وSOLID | 12/20 | واجهات المستودعات مفصولة حسب المجال (`Repositories.kt:27-121`)، لكن `LearningStore` يجمعها كلها ويُحقن ككتلة (`AppServices.kt:75-112`)، والواجهة تتجاوز الخدمات (78 استدعاءً) |
| تصميم قاعدة البيانات والترحيلات | 15/20 | ترحيلات مُتحقَّق منها ولقطات وفهارس؛ لكن JSON الإعدادات يحمل أحداثًا، والفكّ الصامت يفقد البيانات، وفهرس الطابور غير مستعمل |
| تكامل الذكاء الاصطناعي | 15/20 | موجّه وخصوصية وإعادة محاولة وميزانية؛ لكن B-1 والاقتران الزمني ولا بثّ |
| قابلية الاختبار والعملية | 14/20 | 471 اختبارًا واختبارات واجهة؛ ولا CI ولا تحليل ثابت |

الأداء الفعلي على الهاتف وزمن الإقلاع والذاكرة: **غير متحقّق**، ولم يدخل في الدرجة.

### قابلية التوسع والابتكار: **66 / 100**

| المحور | الدرجة | الدليل |
|---|---|---|
| إضافة مزوّد أو لغة أو ميزة | 17/20 | مزوّد جديد يحتاج سطرًا في `createHttpProviders` (`Adapters.kt:267-280`)؛ و`AppEdition` يحدّد اللغات (`AppEdition.kt:10-24`) |
| التوسع مع نمو البيانات | 11/20 | قراءات بلا حدّ (`Progress.sq:88-89`، `ReviewService.kt:54`)، وكتابة JSON كامل لكل حدث |
| التوسع في المحتوى | 10/20 | المحتوى كود مولَّد (71k سطر)، وكل تصحيح يحتاج إصدارًا جديدًا، واللغات المجمّدة تُشحن |
| الابتكار التقني | 16/20 | نماذج على الجهاز (llama وwhisper وTesseract) دون خادم، وتوجيه هجين لكل ميزة، وخصوصية بالتصميم |
| الجاهزية للمنصّات | 12/20 | KMP يجعل iOS ممكنًا نظريًا، لكن لا هدف iOS (K-22)، وسطح المكتب أداة تحقق فقط؛ والمكوّنات الأصلية على ARM **غير متحقّق** منها |

**الخلاصة:** الأساس المعماري سليم وأفضل من المعتاد في مشروع يديره شخص واحد بالذكاء الاصطناعي: حقن صريح، وفصل للمنصّة، وخصوصية مركزية، وترحيلات مُتحقَّق منها. الخطر الأكبر الآن ليس في البنية الكبرى. هو في ثلاثة أشياء صغيرة قد تؤذي التجربة الأولى على الهاتف: بيانات التجربة في كائن JSON قد يُمحى بصمت، وموجّه لا يطابق المزوّد عند البديل، وغياب CI وسجل الأعطال. تُصلح هذه قبل أي ميزة جديدة.
