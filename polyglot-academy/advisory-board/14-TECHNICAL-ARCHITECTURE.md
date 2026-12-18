# 14. البنية التقنية (الحالية والمستهدفة)

**التفاصيل الكاملة والمخطّطات:** في `02-SOFTWARE-ARCHITECTURE-REVIEW.md`.
**هذا الملف:** القرارات المستهدفة فقط.

## 1. الحالية (ملخّص)

```mermaid
flowchart TD
    A[androidApp / desktopApp] --> U[ui: شاشات Compose]
    U --> UC[uicore: نصوص ومسارات]
    U -->|78 استدعاءً مباشرًا| S[(data: SqlStore / SQLDelight v4)]
    U --> SV[core: خدمات]
    SV --> S
    SV --> AI[core/ai: ProviderRouter]
    AI --> L[محلي: llama.cpp / Whisper]
    AI --> C[سحابي: مفتاح المتعلّم من SecretStore]
    SV --> CT[core/content: نحو 71 ألف سطر محتوى مولَّد]
```

## 2. القرارات المستهدفة

| القرار | من | إلى | المعرّف | المرحلة |
|---|---|---|---|---|
| سلامة الاستيراد | حذف كل الجداول ثم إدراج | حذف الجداول المُصدَّرة فعلًا فقط، داخل معاملة واحدة، مع نسخة سابقة تُحفظ | ENG-01 | 1 |
| فكّ JSON | `decodeOr` يعيد الافتراضي ثم يكتبه | `coerceInputValues` و`ignoreUnknownKeys`، والفشل يوقف الكتابة ويحفظ الأصل في `settings.corrupt` | ENG-02 | 1 |
| الإصدار | `versionCode = 1` | عدد الإيداعات `git rev-list --count HEAD`، و`onDowngrade` يصدّر ثم يعيد البناء | ENG-03 | 1 |
| التشخيص | لا شيء | `CrashJournal` في `core` (واجهة) و`androidApp` (معالج)، ملف دوّار ≤ 256 KB محجوب الأسرار، بلا شبكة | ENG-04 | 1 |
| اختيار الموجّه | من المحرّك المختار | من `providerId` الفعلي. الموجّه يُبنى في `ProviderService` لكل مرشّح | ARC-01 | 2 |
| مخزن الأحداث | قوائم داخل JSON الإعدادات | جداول SQLDelight: `lesson_feedback` و`content_report` و`usage_event` و`cloud_spend`، بترحيل `4.sqm` ينقل البيانات | ARC-02 | 9 |
| القراءات | كل المحاولات، وترشيح في الذاكرة | استعلامات بحدود، واستعمال فهرس `due_at` | ARC-09 | 9 |
| الطبقات | الواجهة تستدعي `store` مباشرة | تُنقل الاستدعاءات تدريجيًا إلى خدمات، وأوّلها `WordCheck.kt:69` (يفقد تقييم الإنجازات) | ARC-05 | 10 |
| الوحدات | `core` واحد ضخم | `core-content` منفصل (بيانات فقط)، وKtor بـ `implementation` لا `api` | ARC-10 | 10 |
| البناء | APK بثلاث معماريات | `splits.abi` أو نكهة `trial` لـ arm64، بلا tessdata للمجمّد | ARC-08 | 9 |
| CI | لا شيء | GitHub Actions على مستودع خاص بالمشروع | ARC-13 | 3 |

## 3. قواعد ثابتة (لا تتغيّر بأي مرحلة)

- **الأسرار:** في `SecretStore` (Android Keystore) فقط، ولا تُصدَّر، ولا تُكتب في سجل.
  - فحص بادئة مفاتيح OpenRouter والمفتاح قبل كل إيداع، ويُضاف إلى CI.
- **الخصوصية:** مفروضة في `ProviderRouter`/`PrivacyPolicy` وحدهما.
- **كل ترحيل:** ملف `.sqm` ولقطة `.db` و`verifyMigrations = true`، واختبار ترحيل من الإصدار السابق.
- **لا مكتبة جديدة** دون ADR في `docs/ARCHITECTURE_DECISIONS.md`.

## 4. ADRs مطلوبة

| ADR | العنوان | يتبع |
|---|---|---|
| ADR-016 | سياسة الاستيراد والمزامنة: ما يُستبدل وما يُحفظ | ENG-01 |
| ADR-017 | رقم الإصدار والرجوع إلى إصدار أقدم | ENG-03 |
| ADR-018 | سجل الأعطال المحلي وحدوده | ENG-04 |
| ADR-019 | نقل مخزن الأحداث من JSON إلى جداول | ARC-02 |
| تصحيح | ADR-002 و`DATABASE_SCHEMA.md` يطابقان الإصدار 4 | ARC-15 |
