package com.polyglot.academy.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.polyglot.academy.core.wordlist.PictureShape
import com.polyglot.academy.core.wordlist.WordPictures

const val WORD_PICTURE_TAG = "word-picture"
private const val TILE = 'T'
private const val INK = 'k'

/**
 * The picture of a word (ART-13), or nothing when it has none. Always shown beside the meaning in words, so
 * screen readers skip it. The colours belong to the drawing and stay the same in both themes, like a photo;
 * only the tile is a little darker in the dark theme.
 */
@Composable
fun WordPicture(wordId: String?, modifier: Modifier = Modifier, size: Dp = 112.dp) {
    val name = WordPictures.nameOf(wordId) ?: return
    val shapes = remember(name) { WordPictures.shapes(name).map { it to it.path?.let { d -> PathParser().parsePathString(d).toPath() } } }
    val tile = Color(WordPictures.colour(TILE)).let { if (PolyglotTheme.colors.isDark) Color(it.red * 0.88f, it.green * 0.88f, it.blue * 0.88f) else it }
    Canvas(modifier.size(size).testTag(WORD_PICTURE_TAG)) {
        drawRoundRect(tile, cornerRadius = CornerRadius(this.size.minDimension * 0.12f))
        scale(this.size.minDimension / WordPictures.GRID, pivot = Offset.Zero) {
            shapes.forEach { (shape, path) -> draw(shape, path, if (shape.colour == TILE) tile else Color(WordPictures.colour(shape.colour))) }
        }
    }
}

private fun DrawScope.draw(shape: PictureShape, path: Path?, colour: Color) {
    val n = shape.numbers
    val ink = Color(WordPictures.colour(INK))
    val passes = if (shape.outlined) listOf(colour to Fill, ink to Stroke(1.8f, join = StrokeJoin.Round)) else listOf(colour to Fill)
    if (shape.kind == PictureShape.Kind.LINE) {
        drawPath(path!!, colour, style = Stroke(n[0], cap = StrokeCap.Round, join = StrokeJoin.Round))
        return
    }
    passes.forEach { (c, style) ->
        when (shape.kind) {
            PictureShape.Kind.CIRCLE -> drawCircle(c, n[2], Offset(n[0], n[1]), style = style)
            PictureShape.Kind.OVAL -> drawOval(c, Offset(n[0] - n[2], n[1] - n[3]), Size(n[2] * 2, n[3] * 2), style = style)
            PictureShape.Kind.BOX -> drawRoundRect(c, Offset(n[0], n[1]), Size(n[2], n[3]), CornerRadius(n[4]), style = style)
            else -> drawPath(path!!, c, style = style)
        }
    }
}
