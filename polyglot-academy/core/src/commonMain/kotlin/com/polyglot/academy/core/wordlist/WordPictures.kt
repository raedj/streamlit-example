package com.polyglot.academy.core.wordlist

import com.polyglot.academy.content.images.GeneratedPictures

/** One shape of a picture on a 64 x 64 grid. [outlined] shapes get the dark line every picture shares. */
data class PictureShape(val kind: Kind, val colour: Char, val outlined: Boolean, val numbers: List<Float>, val path: String?) {
    /** CIRCLE: x y r. OVAL: x y rx ry. BOX: x y width height corner. PATH: filled [path]. LINE: [path] drawn with width numbers[0]. */
    enum class Kind { CIRCLE, OVAL, BOX, PATH, LINE }
}

/**
 * Pictures of everyday things (ART-13): original drawings shared by the English, Chinese and Malay words
 * for the same thing. Only words whose main meaning can be drawn have one; see content/images/words.tsv.
 */
object WordPictures {
    const val GRID = 64f

    private val shapeRows: Map<String, String> by lazy { GeneratedPictures.shapes.associate { it.substringBefore('|') to it.substringAfter('|') } }
    private val byWord: Map<String, String> by lazy {
        GeneratedPictures.words.flatMap { row -> row.split(' ').let { r -> r.drop(1).map { it to r[0] } } }.toMap()
    }

    val names: Set<String> get() = shapeRows.keys
    /** Every word id that has a picture: word-list ids, and the ids of the same words in the hand-written lessons. */
    val wordIds: Set<String> get() = byWord.keys

    /** The picture of a word, by its word-list or lesson id; null when it has none. */
    fun nameOf(wordId: String?): String? = wordId?.let { byWord[it] }

    fun colour(letter: Char): Long = GeneratedPictures.colours.getValue(letter)

    fun shapes(name: String): List<PictureShape> = shapeRows[name].orEmpty().split(';').filter { it.isNotEmpty() }.map(::parse)

    private fun parse(row: String): PictureShape {
        val bare = row.startsWith("-")
        val (kind, colour, rest) = row.removePrefix("-").split(' ', limit = 3)
        fun numbers() = rest.split(' ').map { it.toFloat() }
        return when (kind) {
            "c" -> PictureShape(PictureShape.Kind.CIRCLE, colour[0], !bare, numbers(), null)
            "e" -> PictureShape(PictureShape.Kind.OVAL, colour[0], !bare, numbers(), null)
            "b" -> PictureShape(PictureShape.Kind.BOX, colour[0], !bare, numbers(), null)
            "p" -> PictureShape(PictureShape.Kind.PATH, colour[0], !bare, emptyList(), rest)
            "l" -> PictureShape(PictureShape.Kind.LINE, colour[0], false, listOf(rest.substringBefore(' ').toFloat()), rest.substringAfter(' '))
            else -> error("unknown picture shape $kind")
        }
    }
}
