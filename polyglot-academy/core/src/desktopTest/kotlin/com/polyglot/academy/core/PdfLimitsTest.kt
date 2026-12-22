package com.polyglot.academy.core

import com.polyglot.academy.core.media.PdfTextExtractor
import com.polyglot.academy.core.media.PdfTextResult
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.fail

/** ENG-22: a limit on everything a PDF may expand to, and T4 (a thousand damaged files, none of them crash the reader). */
class PdfLimitsTest {
    private fun fixture(name: String) = javaClass.getResourceAsStream("/pdf/$name")!!.readBytes()

    private fun zlib(b: ByteArray): ByteArray {
        val d = Deflater(Deflater.BEST_COMPRESSION).apply { setInput(b); finish() }
        val out = ByteArrayOutputStream(); val buf = ByteArray(64 * 1024)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end(); return out.toByteArray()
    }

    /** One page of real text, then [bombs] pages whose content each expands to 32 MB: 768 MB in all, more than the test heap. */
    private fun bomb(bombs: Int): ByteArray {
        val out = ByteArrayOutputStream()
        fun w(s: String) = out.write(s.toByteArray(Charsets.ISO_8859_1))
        w("%PDF-1.7\n")
        val kids = (0..bombs).joinToString(" ") { "${10 + it * 2} 0 R" }
        w("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        w("2 0 obj\n<< /Type /Pages /Kids [$kids] /Count ${bombs + 1} >>\nendobj\n")
        w("3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")
        val zeros = zlib(ByteArray(32 * 1024 * 1024) { ' '.code.toByte() })
        for (i in 0..bombs) {
            val page = 10 + i * 2
            w("$page 0 obj\n<< /Type /Page /Parent 2 0 R /Contents ${page + 1} 0 R /Resources << /Font << /F1 3 0 R >> >> >>\nendobj\n")
            val data = if (i == 0) zlib("BT /F1 10 Tf (Hello) Tj ET".toByteArray()) else zeros
            w("${page + 1} 0 obj\n<< /Filter /FlateDecode /Length ${data.size} >>\nstream\n"); out.write(data); w("\nendstream\nendobj\n")
        }
        w("trailer\n<< /Root 1 0 R >>\n%%EOF\n")
        return out.toByteArray()
    }

    @Test fun aFileThatExpandsPastTheLimitIsReadOnlyUpToIt() {
        val started = System.nanoTime()
        val r = PdfTextExtractor.extract(bomb(24))
        assertEquals("Hello", assertIs<PdfTextResult.Text>(r).text)
        val seconds = (System.nanoTime() - started) / 1e9
        if (seconds > 30) fail("took ${seconds}s")
    }

    @Test fun aThousandDamagedFilesNeverCrashTheReader() {
        val samples = listOf(fixture("reportlab_winansi.pdf"), fixture("libreoffice_arabic_mixed.pdf"), fixture("libreoffice_multilingual.pdf"))
        val tokens = listOf("<<", ">>", "[", "]", "(", ")", "0 R", " 99999999 0 R", "/Filter /FlateDecode", "stream\n", "endstream", "obj", "-1", "1e308", "/Length 999999999", "\\")
            .map { it.toByteArray(Charsets.ISO_8859_1) }
        repeat(1000) { seed ->
            val rnd = Random(seed)
            var b = samples[seed % samples.size].copyOf()
            repeat(1 + rnd.nextInt(12)) {
                if (b.isEmpty()) return@repeat
                b = when (rnd.nextInt(4)) {
                    0 -> b.also { if (it.isNotEmpty()) it[rnd.nextInt(it.size)] = rnd.nextInt(256).toByte() }
                    1 -> b.copyOf(if (b.size < 10) b.size else 9 + rnd.nextInt(b.size - 9))
                    2 -> { val at = rnd.nextInt(b.size + 1); b.copyOfRange(0, at) + tokens[rnd.nextInt(tokens.size)] + b.copyOfRange(at, b.size) }
                    else -> { val from = rnd.nextInt(b.size); val to = (from + rnd.nextInt(200)).coerceAtMost(b.size); b.copyOfRange(0, from) + b.copyOfRange(to, b.size) }
                }
            }
            try { PdfTextExtractor.extract(b) } catch (e: Throwable) { fail("seed $seed: ${e::class.simpleName}: ${e.message}") }
        }
    }
}
