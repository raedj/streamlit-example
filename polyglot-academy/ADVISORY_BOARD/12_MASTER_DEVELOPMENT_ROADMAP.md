# 12. خارطة الطريق الرئيسية

**الشرط الحاكم:** لا تبدأ المراحل 2–6 قبل موافقة صاحب المشروع على هذه الخطة. المرحلتان 0 و1 تحقّق وتوثيق وإصلاح، لا تطوير ميزات.

التقديرات بأيام عمل لجلسات تطوير بالذكاء الاصطناعي مع بناء واختبار كاملين لكل جزء، وهي تقديرية.

| المرحلة | الاسم | التوصيات | المدة التقديرية | شرط الخروج |
|---|---|---|---|---|
| 0 | تدقيق المشروع | هذا المجلس؛ [REC-031](10_CONSOLIDATED_RECOMMENDATIONS.md) | منجزة (2026-12-18) | موافقة صاحب المشروع على الخطة |
| 1 | الإصلاحات الحرجة والتحقق | [REC-001](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-002](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-003](10_CONSOLIDATED_RECOMMENDATIONS.md) | 3–5 أيام + وقت صاحب المشروع على هاتفه | كل بند في قائمة الهاتف له نتيجة؛ Gemini يتصل أو سببه معروف؛ الوثائق متّسقة |
| 2 | التطوير التعليمي | [REC-008](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-010](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-035](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-009](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-012](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-013](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-026](10_CONSOLIDATED_RECOMMENDATIONS.md) | 15–20 يومًا | معايير القبول لكل توصية في [14](14_TESTING_AND_ACCEPTANCE_CRITERIA.md) |
| 3 | محرّك الذكاء الاصطناعي | [REC-016](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-005](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-014](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-017](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-015](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-007](10_CONSOLIDATED_RECOMMENDATIONS.md) | 20–30 يومًا | أرقام قياس مسجّلة؛ النغمات تجتاز مجموعة الاختبار الصناعية |
| 4 | المحرّك المعرفي | [REC-004](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-011](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-030](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-022](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-018](10_CONSOLIDATED_RECOMMENDATIONS.md)، ثم [REC-006](10_CONSOLIDATED_RECOMMENDATIONS.md) | 15–20 يومًا | فحص الاحتفاظ يعمل؛ FSRS لا يصير افتراضيًا إلا بعد قياس |
| 5 | تجربة المستخدم | [REC-019](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-021](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-020](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-032](10_CONSOLIDATED_RECOMMENDATIONS.md) | 10–14 يومًا | لمسة واحدة إلى أول تمرين؛ محادثة صوتية محلية على الهاتف |
| 6 | الابتكار والمؤجَّل | [REC-027](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-034](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-029](10_CONSOLIDATED_RECOMMENDATIONS.md)؛ [REC-028](10_CONSOLIDATED_RECOMMENDATIONS.md) و[REC-033](10_CONSOLIDATED_RECOMMENDATIONS.md) لا تبدآن | بحسب القرار | قرار صاحب المشروع لكل بند |
| 7 | الاختبار الشامل | [REC-023](10_CONSOLIDATED_RECOMMENDATIONS.md)، [REC-025](10_CONSOLIDATED_RECOMMENDATIONS.md)، تجربة مع 3–5 متعلّمين | 5 أيام + 4 أسابيع تجربة | نتائج الاحتفاظ والتحديد للمختبرين مسجّلة |
| 8 | جاهزية الإصدار | [REC-024](10_CONSOLIDATED_RECOMMENDATIONS.md)؛ تحقق من المنافسين بالبحث | 2–4 أيام بعد القرار | AAB موقّع في مسار اختبار داخلي، إن قرّر النشر |

## الترتيب داخل P1 (من المراجعة المتبادلة)
تسع توصيات P1 كثيرة لمطوّر واحد. تُنفّذ أولًا الأرخص والأعلى أثرًا: **REC-004، REC-008، REC-011، REC-016**. ثم يُعاد التقييم بعد أسبوعين من بيانات الاحتفاظ قبل REC-006 وREC-007 وREC-014.

## الاعتماديات
```
REC-001 ─┬─> REC-014 ─┬─> REC-015
         │            └─> REC-020
         ├─> REC-017
         └─> REC-007
REC-004 ─┬─> REC-006
         └─> REC-021 <── REC-010, REC-011
REC-018 ──> REC-020
```

## معيار فكّ تجميد اللغات
بحسب [REC-031](10_CONSOLIDATED_RECOMMENDATIONS.md): جولة الهاتف ناجحة، واحتفاظ فعلي بعد 30 يومًا لا يقلّ عن 70% في اللغات الثلاث. القرار بعدها لصاحب المشروع.
