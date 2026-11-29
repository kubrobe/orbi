package com.kubrobe.orbi.data.importer

import android.content.Context
import android.net.Uri
import com.kubrobe.orbi.domain.PdfWord
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Reads every word of a PDF with its position, so table layouts can be reconstructed. */
object PdfWordsReader {
    private const val MAX_BYTES = 20 * 1024 * 1024
    private const val MAX_PAGES = 200

    /** @throws IOException when the file can't be read, is too big, or isn't a readable PDF. */
    fun read(context: Context, uri: Uri): List<PdfWord> {
        PDFBoxResourceLoader.init(context.applicationContext)
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readLimited(MAX_BYTES) }
            ?: throw IOException("cannot open file")
        PDDocument.load(bytes).use { doc ->
            if (doc.numberOfPages > MAX_PAGES) throw IOException("too many pages")
            val collector = WordCollector()
            collector.sortByPosition = true
            collector.getText(doc)
            return collector.words
        }
    }

    private fun InputStream.readLimited(limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            val n = read(buffer)
            if (n < 0) break
            total += n
            if (total > limit) throw IOException("file too large")
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }
}

/**
 * PDFBox hands over runs of text that may contain spaces ("62 682.00"); this splits them into
 * single words with their own boxes, like `pdftotext -bbox` does.
 */
private class WordCollector : PDFTextStripper() {
    val words = mutableListOf<PdfWord>()

    override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
        val positions = textPositions ?: return
        val current = mutableListOf<TextPosition>()
        for (tp in positions) {
            val u = tp.unicode ?: continue
            if (u.isBlank()) flush(current) else current += tp
        }
        flush(current)
    }

    private fun flush(current: MutableList<TextPosition>) {
        if (current.isEmpty()) return
        val x0 = current.minOf { it.xDirAdj }
        val x1 = current.maxOf { it.xDirAdj + it.widthDirAdj }
        val height = current.maxOf { it.heightDir }
        val baseline = current.maxOf { it.yDirAdj }
        words += PdfWord(
            page = currentPageNo,
            x0 = x0,
            x1 = x1,
            yCenter = baseline - height / 2f,
            text = current.joinToString("") { it.unicode ?: "" },
        )
        current.clear()
    }
}
