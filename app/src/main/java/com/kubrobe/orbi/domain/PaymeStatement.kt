package com.kubrobe.orbi.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** One word from a PDF page with its position (points, origin top-left). */
data class PdfWord(val page: Int, val x0: Float, val x1: Float, val yCenter: Float, val text: String) {
    val xCenter: Float get() = (x0 + x1) / 2f
}

/** One payment from a Payme "Tranzaksiyalar bo'yicha ko'chirma" statement. Amounts are in UZS. */
data class StatementRow(
    val dateTime: LocalDateTime,
    val direction: CaptureDirection,
    val amountMinor: Long,
    /** "Yetkazib beruvchi nomi": the shop or person (e.g. "Korzinka - GO Yangishahar", "Aliyev B."). */
    val merchant: String,
    /** Payme's own category label, e.g. "общепит", "перевод". */
    val categoryLabel: String?,
) {
    /** Stable id so importing the same statement twice never duplicates anything. */
    val ref: String
        get() = "payme:${dateTime.format(REF_FMT)}:${direction.name.first()}:$amountMinor"

    private companion object {
        val REF_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
    }
}

data class StatementParseResult(val rows: List<StatementRow>, val skippedRows: Int)

/**
 * Reads the table in a Payme statement PDF from word positions.
 *
 * Each payment has one "main line" that starts with its date (dd-MM-yyyy); longer cells wrap onto
 * lines above and below it, centered on that line. So every word belongs to the nearest main line,
 * and to a column by its x position. Columns come from the header when it is recognized (Uzbek),
 * otherwise from the data itself.
 */
object PaymeStatementParser {
    private val dateRx = Regex("^\\d{2}-\\d{2}-\\d{4}$")
    private val timeRx = Regex("^\\d{2}:\\d{2}(:\\d{2})?$")
    private val amountRx = Regex("^(\\d{1,3}(?: \\d{3})*|\\d+)[.,]\\d{2}$")
    private val dateFmt = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    private const val MIN_HALF = 12f

    private val expenseTypes = listOf("chiqim", "расход", "списание", "expense", "outgoing", "debit")
    private val incomeTypes = listOf("kirim", "приход", "поступление", "зачисление", "income", "incoming", "credit")
    private val failedStatus = listOf("bekor", "qaytar", "rad", "xato", "отмен", "возврат", "отклон", "ошибк", "cancel", "refund", "reject", "fail", "error")

    private data class Columns(
        val providerStart: Float,
        val orgStart: Float,
        val amountStart: Float,
        val categoryStart: Float,
        val categoryEnd: Float,
        val statusStart: Float?,
        val statusEnd: Float?,
    )

    /** @return null when the file doesn't look like a Payme statement at all. */
    fun parse(words: List<PdfWord>): StatementParseResult? {
        val rows = mutableListOf<StatementRow>()
        var skipped = 0
        var sawAnchor = false
        for ((_, pageWords) in words.groupBy { it.page }.toSortedMap()) {
            val anchors = pageWords.filter { dateRx.matches(it.text) }.sortedBy { it.yCenter }
            if (anchors.isEmpty()) continue
            sawAnchor = true
            val cols = detectColumns(pageWords, anchors) ?: return null

            anchors.forEachIndexed { i, anchor ->
                val prevY = anchors.getOrNull(i - 1)?.yCenter
                val nextY = anchors.getOrNull(i + 1)?.yCenter
                // Rows are centered on their main line, so split halfway between neighbours.
                val halfUp = if (prevY != null) (anchor.yCenter - prevY) / 2f else maxOf(MIN_HALF, nextY?.let { (it - anchor.yCenter) / 2f } ?: MIN_HALF)
                val halfDown = if (nextY != null) (nextY - anchor.yCenter) / 2f else maxOf(MIN_HALF, prevY?.let { (anchor.yCenter - it) / 2f } ?: MIN_HALF)
                val top = anchor.yCenter - halfUp
                val bottom = anchor.yCenter + halfDown
                val band = pageWords.filter { it.yCenter >= top && it.yCenter < bottom }
                val row = readRow(anchor, band, cols)
                if (row == null) skipped++ else rows += row
            }
        }
        if (!sawAnchor) return null
        return StatementParseResult(rows, skipped)
    }

    private fun lineOf(anchor: PdfWord, band: List<PdfWord>) =
        band.filter { kotlin.math.abs(it.yCenter - anchor.yCenter) < 2f }.sortedBy { it.x0 }

    private fun readRow(anchor: PdfWord, band: List<PdfWord>, c: Columns): StatementRow? {
        val line = lineOf(anchor, band)
        val date = runCatching { LocalDate.parse(anchor.text, dateFmt) }.getOrNull() ?: return null
        val timeWord = line.firstOrNull { it.x0 > anchor.x1 && timeRx.matches(it.text) } ?: return null
        val time = runCatching { LocalTime.parse(if (timeWord.text.length == 5) timeWord.text + ":00" else timeWord.text) }.getOrNull() ?: return null
        val typeWord = line.firstOrNull { it.x0 > timeWord.x1 } ?: return null
        val typeText = typeWord.text.lowercase()
        val direction = when {
            expenseTypes.any { typeText.startsWith(it) } -> CaptureDirection.EXPENSE
            incomeTypes.any { typeText.startsWith(it) } -> CaptureDirection.INCOME
            else -> CaptureDirection.UNKNOWN
        }

        val amountText = line.filter { it.xCenter >= c.amountStart && it.xCenter < c.categoryStart }.joinToString(" ") { it.text }
        if (!amountRx.matches(amountText)) return null
        val amount = AmountText.parse(amountText, CurrencyCode.UZS) ?: return null

        if (c.statusStart != null && c.statusEnd != null) {
            val status = band.filter { it.xCenter >= c.statusStart && it.xCenter < c.statusEnd }.joinToString(" ") { it.text }.lowercase()
            if (failedStatus.any { it in status }) return null
        }

        fun cell(from: Float, to: Float) = band
            .filter { it.xCenter >= from && it.xCenter < to }
            .sortedWith(compareBy<PdfWord> { it.yCenter }.thenBy { it.x0 })
            .joinToString(" ") { it.text }
            .replace(Regex("\\s+"), " ")
            .trim()

        val provider = cell(c.providerStart, c.orgStart)
        val org = cell(c.orgStart, c.amountStart)
        val category = line.filter { it.xCenter >= c.categoryStart && it.xCenter < c.categoryEnd }
            .joinToString(" ") { it.text }.trim().ifEmpty { null }
        val merchant = provider.ifEmpty { org }.ifEmpty { "Payme" }.take(80)
        return StatementRow(LocalDateTime.of(date, time), direction, amount, merchant, category)
    }

    private fun detectColumns(page: List<PdfWord>, anchors: List<PdfWord>): Columns? {
        // Data-driven positions from the main lines.
        val lines = anchors.map { a -> page.filter { kotlin.math.abs(it.yCenter - a.yCenter) < 2f }.sortedBy { it.x0 } }
        val typeEnd = lines.mapNotNull { l -> l.getOrNull(2)?.x1 }.maxOrNull() ?: return null
        var amountStart = Float.MAX_VALUE
        var amountEnd = 0f
        for (l in lines) {
            val span = amountSpan(l) ?: continue
            amountStart = minOf(amountStart, span.first)
            amountEnd = maxOf(amountEnd, span.second)
        }
        if (amountStart == Float.MAX_VALUE) return null

        // Header positions when the header is in Uzbek (the format we have seen).
        val header = page.filter { it.yCenter < anchors.first().yCenter - 6f }
        fun headerX(vararg names: String) = header.filter { w -> names.any { w.text.equals(it, ignoreCase = true) } }.sortedBy { it.x0 }
        val beruvchi = headerX("Yetkazib")
        val providerStart = beruvchi.getOrNull(0)?.x0?.minus(4f) ?: typeEnd + 2f
        val orgStart = beruvchi.getOrNull(1)?.x0?.minus(4f) ?: ((typeEnd + amountStart) / 2f)
        val kategoriya = headerX("Kategoriya", "Категория", "Category").firstOrNull()
        val categoryStart = minOf(kategoriya?.x0?.minus(4f) ?: (amountEnd + 2f), amountEnd + 2f)
        val recipient = headerX("Qabul").firstOrNull()
        val categoryEnd = recipient?.x0?.minus(2f) ?: (amountEnd + 70f)
        val holati = headerX("holati").firstOrNull()
        val statusStart = holati?.let { h -> header.filter { kotlin.math.abs(it.yCenter - h.yCenter) < 2f && it.x1 <= h.x0 + 1f }.maxByOrNull { it.x0 }?.x0 ?: h.x0 }?.minus(4f)
        val statusEnd = statusStart?.plus(45f)
        return Columns(providerStart, orgStart, amountStart - 2f, categoryStart, categoryEnd, statusStart, statusEnd)
    }

    /** Finds "62 682.00" split over words on a main line; returns its x range. */
    private fun amountSpan(line: List<PdfWord>): Pair<Float, Float>? {
        for (end in line.indices) {
            if (!Regex("^\\d+[.,]\\d{2}$").matches(line[end].text)) continue
            var start = end
            while (start > 0 && Regex("^\\d{1,3}$").matches(line[start - 1].text) && line[start].x0 - line[start - 1].x1 < 4f) start--
            val text = line.subList(start, end + 1).joinToString(" ") { it.text }
            if (amountRx.matches(text)) return line[start].x0 to line[end].x1
        }
        return null
    }
}

/** Maps Payme's category labels (Russian or Uzbek) to Orbi's seeded category keys. Null = let the user decide. */
object PaymeCategoryMap {
    private val table = listOf(
        "transfers" to listOf("перевод", "o'tkazma", "otkazma", "transfer"),
        "food" to listOf("общепит", "ресторан", "кафе", "продукт", "супермаркет", "ovqat", "oziq", "kafe", "restoran", "food"),
        "transport" to listOf("транспорт", "такси", "transport", "taksi", "taxi"),
        "phone" to listOf("интернет", "связь", "мобил", "internet", "aloqa", "telefon", "mobile"),
        "education" to listOf("образован", "учеб", "ta'lim", "talim", "education"),
        "dorm" to listOf("коммун", "аренда", "kommunal", "ijara", "utilit"),
        "health" to listOf("медицин", "аптек", "здоров", "tibbiyot", "dorixona", "health", "pharm"),
        "gym" to listOf("спорт", "фитнес", "sport", "fitness"),
        "fun" to listOf("развлеч", "кино", "ko'ngil", "kino", "entertain"),
        "gifts" to listOf("подар", "sovg'a", "gift"),
        "shopping" to listOf("магазин", "одежд", "do'kon", "dokon", "kiyim", "shop"),
    )

    fun seedKeyFor(label: String?): String? {
        val l = CaptureParser.normalize(label ?: return null).lowercase()
        return table.firstOrNull { (_, words) -> words.any { it in l } }?.first
    }
}
