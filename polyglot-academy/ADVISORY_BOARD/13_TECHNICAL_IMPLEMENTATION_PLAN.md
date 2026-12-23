# 13. خطة التنفيذ الفني

قواعد ثابتة لكل جزء تنفيذ (من سجل المشروع، ولا تتغيّر):
- لا مفاتيح ولا أسرار في الكود. المفاتيح في SecretStore ولا تُصدَّر.
- بناء كامل واختبارات قبل كل التزام، ونتيجة البناء تُذكر كما هي.
- التزام واحد لكل جزء، ودفع إلى الفرع، وتحديث `docs/AUDIT_2026-10-31_AR.md` و`docs/TEACHING_PLAN_AR.md`.
- كل محتوى يولّده الذكاء الاصطناعي يوسم «غير مراجع»، ولا يدخل الدرجات نصٌّ حر.
- قبل أي مكتبة أو نموذج: فحص الرخصة والحجم والأداء، وتسجيله في `docs/licenses`.
- العمل دون إنترنت لا ينكسر؛ السحابة لا تُستدعى دون موافقة.

## المرحلة 1
| التوصية | التغييرات |
|---|---|
| REC-001 | `docs/DEVICE_CHECKLIST_AR.md`: صوت، ميكروفون، ترديد، تعرّف، Whisper (زمن)، معلّم محلي (زمن أول رمز، رموز/ثانية)، TalkBack على درس كامل، اهتزاز، ويدجت، إشعار، OCR بالكاميرا، تصدير واستعادة، مزامنة إن توفّر خادم، Gemini. |
| REC-002 | `tools/state_report.py` يقرأ `*/build/test-results/**/TEST-*.xml` ويكتب `docs/PROJECT_STATE.json`؛ تحديث يدوي لـ`RELEASE_READINESS_REPORT.md` و`TRIAL_PLAN_AR.md`. |
| REC-003 | بحسب رسالة الخطأ؛ اختبار MockEngine للحالة. |

## المرحلة 2
| التوصية | التغييرات |
|---|---|
| REC-008 | `core/model/`: حقل `optionNotes: Map<String,String>` اختياري؛ `Dsl.kt`: توليد ملاحظة «X = معنى» للخيارات الآلية من قائمة الكلمات؛ `ui/feature/lesson/FeedbackPanel`: عرضها. |
| REC-010 | `core/assessment/CanDo.kt`: قائمة جمل لكل مستوى ومهارة، كل جملة مرتبطة بمعرّف مهمة/درس؛ حالة محسوبة من سجل الإنجاز؛ `ui/feature/progress/`. |
| REC-035 | `core/drills/MinimalPairs.kt`: استخراج أزواج بمسافة تحرير صوتية 1 من قوائم الكلمات (قواعد إملائية لكل لغة)؛ تمرين اختيار بالسماع. |
| REC-009 | `core/learning/Interference.kt`: قائمة `(regex, لغة, مفتاح ملاحظة)`؛ استدعاء من `AnswerChecker` عند الخطأ. |
| REC-012 | إعداد `immersion` في الملف الشخصي؛ اختيار لغة التعليمات بحسب المستوى؛ زر «ترجمة» في رأس التمرين. |
| REC-013 | بعد فحص الرخصة فقط: عمود `hsk` في بيانات الصينية عبر `tools/gen_wordlists.py`. |
| REC-026 | تعديل بيانات؛ `tools/flag_content.py` لإعادة الفحص. |

## المرحلة 3
| التوصية | التغييرات |
|---|---|
| REC-016 | جدول `ai_usage(provider, day, tokens_in, tokens_out, seconds)` في SQLDelight مع ترحيل؛ قراءة `usage` من استجابات المزوّدين؛ فحص السقف في `ProviderRouter` قبل الإرسال. |
| REC-005 | `core/tutor/Grounding.kt`: فهرس نصي (كلمات مفتاحية ← موضوع قواعد/مدخل) يُبنى عند الإقلاع؛ حدّ رموز ثابت للمقتطف؛ وسم `AiSuggestion` على كل تصحيح. |
| REC-014 | `core/localai/Benchmark.kt`: موجّه ثابت، قياس زمن أول رمز ورموز/ثانية؛ `ActivityManager.MemoryInfo.availMem` على أندرويد؛ إدخال نموذج جديد مع SHA-256 بعد فحص الرخصة. |
| REC-017 | مجموعة جمل في `content/asr_eval/`؛ حساب WER (مسافة تحرير على الكلمات؛ على الأحرف للصينية). |
| REC-015 | `core/ai/TaskPolicy.kt`: `enum Task` وترتيب مفضّل؛ `RoutingContext.task`. |
| REC-007 | `core/speech/Pitch.kt` (YIN، إطار 40 ms، قفزة 10 ms، 16 kHz)؛ `core/mandarin/ToneCheck.kt` (تقطيع بالطاقة إلى عدد مقاطع البينيين، تطبيع بالنصف-نغمة حول الوسيط، مقارنة بالانحدار والانحناء)؛ رسم المنحنى في Compose Canvas. |

## المرحلة 4
| التوصية | التغييرات |
|---|---|
| REC-004 | `core/analytics/RetentionProbe.kt`: اختيار 5 عناصر بعمر 7/30/90 ± 3 أيام دون مراجعة في آخر 3 أيام؛ جدول `retention_probe`؛ بطاقة واحدة في الرئيسية أسبوعيًا. |
| REC-011 | `core/learning/Weakness.kt`: عدّ الأخطاء في 14 يومًا بحسب `topicId`/نوع التمرين؛ عتبة؛ جلسة من التمارين الموجودة؛ حدّ يومي للمستحق بعد غياب طويل («عودة لطيفة»). |
| REC-030 | ADR جديد؛ اختبار يفحص نصوص `EnglishStrings`/`ArabicStrings` ووحدة الاسترخاء. |
| REC-022 | `docs/MOTIVATION_RULES_AR.md`؛ اختبار على نصوص الإشعارات. |
| REC-018 | علم `deferCorrections` في جلسة المحادثة؛ ملخّص يغذّي سجل الأخطاء. |
| REC-006 | `core/srs/Fsrs.kt` خلف `Scheduler`؛ حقول `stability`/`difficulty` جديدة دون حذف حقول SM-2؛ `tools` أو اختبار لإعادة تشغيل السجل وحساب log-loss. |

## المرحلتان 5 و7
| التوصية | التغييرات |
|---|---|
| REC-019 | زر «ابدأ الآن» في `RecommendationCard`؛ `Intent` مع مسار في الويدجت والإشعار. |
| REC-021 | بطاقة في `Progress.kt` تقرأ من REC-004/010/011. |
| REC-020 | شاشة جديدة تعيد استعمال `AudioCapture` و`Speaker` و`OnDeviceProvider`؛ `Speaker.stop()` عند اللمس. |
| REC-032 | `tools/tutor_eval.py` (المفتاح من متغيّر البيئة، لا يُطبع). |
| REC-023 | جدول `lesson_feedback`، وتوسيع ملف التصدير. |
| REC-025 | `tools/size_budget.py` وملف `docs/perf_budget.json`. |
