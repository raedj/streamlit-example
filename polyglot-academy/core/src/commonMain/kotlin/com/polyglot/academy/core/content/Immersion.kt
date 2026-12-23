package com.polyglot.academy.core.content

import com.polyglot.academy.core.model.CefrLevel
import com.polyglot.academy.core.model.Gloss
import com.polyglot.academy.core.model.LanguageCode

/** An exercise instruction in the language being learned, with its pinyin for Mandarin. */
data class TargetInstruction(val text: String, val reading: String? = null)

/**
 * Immersion (ADVISORY_BOARD REC-012): from level [FROM_LEVEL], the short instructions that every lesson repeats
 * are shown in the language being learned, with a button for the translation. Only the shared instructions
 * ([Instr]) are covered; an instruction written for one exercise stays in the explanation language.
 *
 * The Mandarin and Malay texts were written with AI help and have not been checked by a native speaker.
 */
object Immersion {
    val FROM_LEVEL = CefrLevel.A2
    val languages = setOf(LanguageCode.ENGLISH, LanguageCode.MANDARIN, LanguageCode.MALAY)

    private val zh: Map<Gloss, TargetInstruction> = mapOf(
        Instr.recall to TargetInstruction("这个怎么说？", "Zhège zěnme shuō?"),
        Instr.grammarNote to TargetInstruction("读一读这个语法规则。下面的练习会用到它。", "Dú yi dú zhège yǔfǎ guīzé. Xiàmiàn de liànxí huì yòngdào tā."),
        Instr.flashcard to TargetInstruction("新词：听一听，再看看意思和例句。", "Xīn cí: tīng yi tīng, zài kànkan yìsi hé lìjù."),
        Instr.matching to TargetInstruction("把每个词和它的意思配对。", "Bǎ měi gè cí hé tā de yìsi pèiduì."),
        Instr.meaning to TargetInstruction("选择正确的意思。", "Xuǎnzé zhèngquè de yìsi."),
        Instr.whichWord to TargetInstruction("哪个词是这个意思？", "Nǎge cí shì zhège yìsi?"),
        Instr.listen to TargetInstruction("听一听，选出你听到的内容。", "Tīng yi tīng, xuǎnchū nǐ tīngdào de nèiróng."),
        Instr.speak to TargetInstruction("先听，再大声说出这个句子。", "Xiān tīng, zài dàshēng shuōchū zhège jùzi."),
        Instr.fill to TargetInstruction("填空。", "Tiánkòng."),
        Instr.order to TargetInstruction("把词语排成正确的顺序。", "Bǎ cíyǔ páichéng zhèngquè de shùnxù."),
        Instr.translate to TargetInstruction("翻译成中文。", "Fānyì chéng Zhōngwén."),
        Instr.dictation to TargetInstruction("听写：把你听到的打出来。", "Tīngxiě: bǎ nǐ tīngdào de dǎ chūlái."),
        Instr.tone to TargetInstruction("这个音节是第几声？", "Zhège yīnjié shì dì jǐ shēng?"),
        Instr.choose to TargetInstruction("选择最合适的答案。", "Xuǎnzé zuì héshì de dá'àn."),
        Instr.write to TargetInstruction("写一段短文。", "Xiě yí duàn duǎnwén."),
    )

    private val ms: Map<Gloss, TargetInstruction> = mapOf(
        Instr.recall to TargetInstruction("Bagaimanakah anda menyebut ini?"),
        Instr.grammarNote to TargetInstruction("Baca peraturan ini. Latihan seterusnya menggunakannya."),
        Instr.flashcard to TargetInstruction("Perkataan baharu: dengar, kemudian baca maksud dan contohnya."),
        Instr.matching to TargetInstruction("Padankan setiap perkataan dengan maksudnya."),
        Instr.meaning to TargetInstruction("Pilih maksud yang betul."),
        Instr.whichWord to TargetInstruction("Perkataan manakah yang sama maksudnya?"),
        Instr.listen to TargetInstruction("Dengar dan pilih apa yang anda dengar."),
        Instr.speak to TargetInstruction("Dengar, kemudian sebut ayat itu dengan kuat."),
        Instr.fill to TargetInstruction("Isi tempat kosong."),
        Instr.order to TargetInstruction("Susun perkataan mengikut urutan yang betul."),
        Instr.translate to TargetInstruction("Terjemahkan ke dalam bahasa Melayu."),
        Instr.dictation to TargetInstruction("Dengar dan taip apa yang anda dengar."),
        Instr.choose to TargetInstruction("Pilih jawapan yang paling sesuai."),
        Instr.write to TargetInstruction("Tulis teks pendek."),
    )

    /** The shared instructions; the English text is already in the language being learned. */
    private val en: Map<Gloss, TargetInstruction> = listOf(
        Instr.recall, Instr.grammarNote, Instr.flashcard, Instr.matching, Instr.meaning, Instr.whichWord, Instr.listen,
        Instr.speak, Instr.fill, Instr.order, Instr.dictation, Instr.choose, Instr.write,
    ).associateWith { TargetInstruction(it.en) } + (Instr.translate to TargetInstruction("Translate into English."))

    /** [instruction] in [language] for a lesson of [level], or null: below [FROM_LEVEL], or not a shared instruction. */
    fun instruction(language: LanguageCode, level: CefrLevel, instruction: Gloss): TargetInstruction? {
        if (level < FROM_LEVEL) return null
        return when (language) {
            LanguageCode.ENGLISH -> en[instruction]
            LanguageCode.MANDARIN -> zh[instruction]
            LanguageCode.MALAY -> ms[instruction]
            else -> null
        }
    }
}
