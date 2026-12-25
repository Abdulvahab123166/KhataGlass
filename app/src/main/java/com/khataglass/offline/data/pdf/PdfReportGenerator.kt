package com.khataglass.offline.data.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.khataglass.offline.R
import com.khataglass.offline.data.db.PartyEntity
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.db.TransactionType
import com.khataglass.offline.data.model.CashbookEntry
import com.khataglass.offline.data.model.PartyWithBalance
import com.khataglass.offline.data.model.TransactionWithBalance
import com.khataglass.offline.domain.MoneyUtils
import com.khataglass.offline.domain.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Pure offline PDF generator using Android's native [PdfDocument] + [StaticLayout].
 * Using StaticLayout guarantees proper complex script shaping for Hindi (Devanagari)
 * and Urdu (RTL Arabic/Nastaliq) without bundling heavy third-party PDF libraries.
 */
class PdfReportGenerator(private val context: Context) {

    private val pdfCacheDir: File by lazy {
        File(context.cacheDir, "pdfs").apply { if (!exists()) mkdirs() }
    }

    suspend fun generatePartyStatement(
        bookName: String,
        party: PartyEntity,
        entries: List<TransactionWithBalance>
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val now = System.currentTimeMillis()
        val resolvedBook = bookName.ifBlank { context.getString(R.string.app_name) }

        var totalGave = 0L
        var totalGot = 0L
        for (e in entries) {
            if (e.transaction.type == TransactionType.GAVE) {
                totalGave = MoneyUtils.safeAdd(totalGave, e.transaction.amountPaise)
            } else {
                totalGot = MoneyUtils.safeAdd(totalGot, e.transaction.amountPaise)
            }
        }
        val net = totalGave - totalGot

        val titlePaint = makeTextPaint(18f, COLOR_INK, bold = true)
        val subPaint = makeTextPaint(9.5f, COLOR_MUTED, bold = false)
        val sectionPaint = makeTextPaint(10f, COLOR_INK, bold = true)
        val cellPaint = makeTextPaint(8.5f, COLOR_INK, bold = false)
        val cellMuted = makeTextPaint(7.5f, COLOR_MUTED, bold = false)
        val gavePaint = makeTextPaint(8.5f, COLOR_GAVE, bold = true)
        val gotPaint = makeTextPaint(8.5f, COLOR_GOT, bold = true)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            strokeWidth = 0.8f
        }
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_HEADER_BG }
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD_BG }
        val stripeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_STRIPE }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ACCENT }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas
        var y = MARGIN

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(MARGIN, PAGE_H - 36f, PAGE_W - MARGIN, PAGE_H - 36f, linePaint)
            drawText(c, context.getString(R.string.pdf_footer_offline), MARGIN, PAGE_H - 28f, CONTENT_W * 0.7f, cellMuted)
            drawText(c, context.getString(R.string.pdf_page_number, pNum), MARGIN + CONTENT_W * 0.7f, PAGE_H - 28f, CONTENT_W * 0.3f, cellMuted, Layout.Alignment.ALIGN_OPPOSITE)
        }

        fun drawTableHeader(c: Canvas, top: Float): Float {
            val h = 24f
            c.drawRoundRect(RectF(MARGIN, top, MARGIN + CONTENT_W, top + h), 4f, 4f, headerBg)
            drawText(c, context.getString(R.string.pdf_col_date), MARGIN + 6f, top + 6f, 82f, sectionPaint)
            drawText(c, context.getString(R.string.pdf_col_details), MARGIN + 92f, top + 6f, 175f, sectionPaint)
            drawText(c, context.getString(R.string.you_gave_label), MARGIN + 272f, top + 6f, 75f, makeTextPaint(8.5f, COLOR_GAVE, true), Layout.Alignment.ALIGN_OPPOSITE)
            drawText(c, context.getString(R.string.you_got_label), MARGIN + 352f, top + 6f, 75f, makeTextPaint(8.5f, COLOR_GOT, true), Layout.Alignment.ALIGN_OPPOSITE)
            drawText(c, context.getString(R.string.pdf_col_balance), MARGIN + 432f, top + 6f, 83f, sectionPaint, Layout.Alignment.ALIGN_OPPOSITE)
            return top + h + 4f
        }

        // Top accent bar
        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + 4f), 2f, 2f, accentPaint)
        y += 14f

        y += drawText(canvas, resolvedBook, MARGIN, y, CONTENT_W * 0.65f, titlePaint)
        val genStr = context.getString(R.string.pdf_generated_on, TimeUtils.formatDateTime(now))
        drawText(canvas, genStr, MARGIN + CONTENT_W * 0.6f, MARGIN + 18f, CONTENT_W * 0.4f, cellMuted, Layout.Alignment.ALIGN_OPPOSITE)
        y += 2f
        val typeLabel = if (party.type == PartyType.CUSTOMER) context.getString(R.string.customer) else context.getString(R.string.supplier)
        val partyTitle = "${party.name}  •  $typeLabel"
        y += drawText(canvas, partyTitle, MARGIN, y, CONTENT_W, makeTextPaint(13f, COLOR_INK, true))
        if (party.phone.isNotBlank() || party.address.isNotBlank()) {
            val contact = listOf(party.phone, party.address).filter { it.isNotBlank() }.joinToString("  •  ")
            y += drawText(canvas, contact, MARGIN, y + 2f, CONTENT_W, subPaint)
        }
        y += 14f

        // Summary KPI Card
        val cardH = 56f
        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + cardH), 10f, 10f, cardBg)
        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + cardH), 10f, 10f, Paint(linePaint).apply { style = Paint.Style.STROKE })
        val colW = CONTENT_W / 3f

        drawText(canvas, context.getString(R.string.pdf_total_gave), MARGIN + 12f, y + 10f, colW - 20f, cellMuted)
        drawText(canvas, MoneyUtils.formatRupees(totalGave), MARGIN + 12f, y + 25f, colW - 20f, makeTextPaint(13f, COLOR_GAVE, true))

        canvas.drawLine(MARGIN + colW, y + 12f, MARGIN + colW, y + cardH - 12f, linePaint)
        drawText(canvas, context.getString(R.string.pdf_total_got), MARGIN + colW + 12f, y + 10f, colW - 20f, cellMuted)
        drawText(canvas, MoneyUtils.formatRupees(totalGot), MARGIN + colW + 12f, y + 25f, colW - 20f, makeTextPaint(13f, COLOR_GOT, true))

        canvas.drawLine(MARGIN + colW * 2, y + 12f, MARGIN + colW * 2, y + cardH - 12f, linePaint)
        val netLabel = when {
            net > 0L -> context.getString(R.string.you_will_get)
            net < 0L -> context.getString(R.string.you_will_give)
            else -> context.getString(R.string.settled)
        }
        val netColor = when {
            net > 0L -> COLOR_GAVE
            net < 0L -> COLOR_GOT
            else -> COLOR_MUTED
        }
        drawText(canvas, netLabel, MARGIN + colW * 2 + 12f, y + 10f, colW - 20f, cellMuted)
        drawText(canvas, MoneyUtils.formatRupees(kotlin.math.abs(net)), MARGIN + colW * 2 + 12f, y + 25f, colW - 20f, makeTextPaint(13f, netColor, true))

        y += cardH + 16f
        y = drawTableHeader(canvas, y)

        entries.forEachIndexed { idx, row ->
            val tx = row.transaction
            val dateStr = TimeUtils.formatShortDate(tx.timestampMillis)
            val timeStr = TimeUtils.formatTime(tx.timestampMillis)
            val detailParts = ArrayList<String>(2)
            if (tx.note.isNotBlank()) detailParts.add(tx.note)
            if (tx.receiptFileName != null) detailParts.add("[${context.getString(R.string.pdf_receipt_attached)}]")
            val detailText = detailParts.joinToString("\n").ifBlank { "—" }

            val detailLayout = buildLayout(detailText, 175f, cellPaint)
            val rowH = maxOf(28f, detailLayout.height.toFloat() + 14f)

            if (y + rowH > PAGE_H - 52f) {
                drawFooter(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                canvas = page.canvas
                y = MARGIN
                y = drawTableHeader(canvas, y)
            }

            if (idx % 2 == 1) {
                canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + rowH, stripeBg)
            }

            drawText(canvas, dateStr, MARGIN + 6f, y + 5f, 82f, cellPaint)
            drawText(canvas, timeStr, MARGIN + 6f, y + 16f, 82f, cellMuted)

            canvas.save()
            canvas.translate(MARGIN + 92f, y + 6f)
            detailLayout.draw(canvas)
            canvas.restore()

            if (tx.type == TransactionType.GAVE) {
                drawText(canvas, MoneyUtils.formatRupees(tx.amountPaise), MARGIN + 272f, y + 7f, 75f, gavePaint, Layout.Alignment.ALIGN_OPPOSITE)
            } else {
                drawText(canvas, MoneyUtils.formatRupees(tx.amountPaise), MARGIN + 352f, y + 7f, 75f, gotPaint, Layout.Alignment.ALIGN_OPPOSITE)
            }

            val balColor = when {
                row.runningBalancePaise > 0L -> COLOR_GAVE
                row.runningBalancePaise < 0L -> COLOR_GOT
                else -> COLOR_MUTED
            }
            val suffix = when {
                row.runningBalancePaise > 0L -> " Cr"
                row.runningBalancePaise < 0L -> " Dr"
                else -> ""
            }
            drawText(
                canvas,
                MoneyUtils.formatRupees(kotlin.math.abs(row.runningBalancePaise)) + suffix,
                MARGIN + 432f,
                y + 7f,
                83f,
                makeTextPaint(8f, balColor, true),
                Layout.Alignment.ALIGN_OPPOSITE
            )

            y += rowH
            canvas.drawLine(MARGIN, y, MARGIN + CONTENT_W, y, linePaint)
        }

        if (entries.isEmpty()) {
            y += 28f
            drawText(canvas, context.getString(R.string.no_transactions_yet), MARGIN, y, CONTENT_W, subPaint, Layout.Alignment.ALIGN_CENTER)
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        val safeName = party.name.replace(Regex("[^A-Za-z0-9]+"), "_").take(24).ifBlank { "ledger" }
        val file = File(pdfCacheDir, "Khata_${safeName}_${TimeUtils.formatFileTimestamp(now)}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    suspend fun generateBusinessSummary(
        bookName: String,
        parties: List<PartyWithBalance>
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val now = System.currentTimeMillis()
        val resolvedBook = bookName.ifBlank { context.getString(R.string.app_name) }

        var totalGet = 0L
        var totalGive = 0L
        for (p in parties) {
            if (p.balancePaise > 0L) totalGet = MoneyUtils.safeAdd(totalGet, p.balancePaise)
            else if (p.balancePaise < 0L) totalGive = MoneyUtils.safeAdd(totalGive, -p.balancePaise)
        }

        val titlePaint = makeTextPaint(18f, COLOR_INK, bold = true)
        val subPaint = makeTextPaint(9.5f, COLOR_MUTED, bold = false)
        val sectionPaint = makeTextPaint(9.5f, COLOR_INK, bold = true)
        val cellPaint = makeTextPaint(8.8f, COLOR_INK, bold = false)
        val cellMuted = makeTextPaint(7.5f, COLOR_MUTED, bold = false)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BORDER; strokeWidth = 0.8f }
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_HEADER_BG }
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD_BG }
        val stripeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_STRIPE }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ACCENT }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas
        var y = MARGIN

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(MARGIN, PAGE_H - 36f, PAGE_W - MARGIN, PAGE_H - 36f, linePaint)
            drawText(c, context.getString(R.string.pdf_footer_offline), MARGIN, PAGE_H - 28f, CONTENT_W * 0.7f, cellMuted)
            drawText(c, context.getString(R.string.pdf_page_number, pNum), MARGIN + CONTENT_W * 0.7f, PAGE_H - 28f, CONTENT_W * 0.3f, cellMuted, Layout.Alignment.ALIGN_OPPOSITE)
        }

        fun drawHeader(c: Canvas, top: Float): Float {
            val h = 24f
            c.drawRoundRect(RectF(MARGIN, top, MARGIN + CONTENT_W, top + h), 4f, 4f, headerBg)
            drawText(c, context.getString(R.string.pdf_col_party), MARGIN + 8f, top + 6f, 200f, sectionPaint)
            drawText(c, context.getString(R.string.pdf_col_type), MARGIN + 215f, top + 6f, 75f, sectionPaint)
            drawText(c, context.getString(R.string.you_will_get), MARGIN + 295f, top + 6f, 108f, makeTextPaint(8.5f, COLOR_GAVE, true), Layout.Alignment.ALIGN_OPPOSITE)
            drawText(c, context.getString(R.string.you_will_give), MARGIN + 408f, top + 6f, 106f, makeTextPaint(8.5f, COLOR_GOT, true), Layout.Alignment.ALIGN_OPPOSITE)
            return top + h + 4f
        }

        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + 4f), 2f, 2f, accentPaint)
        y += 14f
        y += drawText(canvas, "$resolvedBook — ${context.getString(R.string.pdf_summary_title)}", MARGIN, y, CONTENT_W, titlePaint)
        y += drawText(canvas, context.getString(R.string.pdf_generated_on, TimeUtils.formatDateTime(now)), MARGIN, y + 2f, CONTENT_W, subPaint)
        y += 14f

        val cardH = 54f
        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + cardH), 10f, 10f, cardBg)
        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + cardH), 10f, 10f, Paint(linePaint).apply { style = Paint.Style.STROKE })
        val half = CONTENT_W / 2f
        drawText(canvas, context.getString(R.string.total_receivable), MARGIN + 14f, y + 9f, half - 24f, cellMuted)
        drawText(canvas, MoneyUtils.formatRupees(totalGet), MARGIN + 14f, y + 24f, half - 24f, makeTextPaint(14f, COLOR_GAVE, true))
        canvas.drawLine(MARGIN + half, y + 12f, MARGIN + half, y + cardH - 12f, linePaint)
        drawText(canvas, context.getString(R.string.total_payable), MARGIN + half + 14f, y + 9f, half - 24f, cellMuted)
        drawText(canvas, MoneyUtils.formatRupees(totalGive), MARGIN + half + 14f, y + 24f, half - 24f, makeTextPaint(14f, COLOR_GOT, true))
        y += cardH + 16f

        y = drawHeader(canvas, y)
        parties.forEachIndexed { idx, p ->
            val rowH = 26f
            if (y + rowH > PAGE_H - 52f) {
                drawFooter(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, MARGIN)
            }
            if (idx % 2 == 1) {
                canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + rowH, stripeBg)
            }
            val typeStr = if (p.party.type == PartyType.CUSTOMER) context.getString(R.string.customer) else context.getString(R.string.supplier)
            drawText(canvas, p.party.name, MARGIN + 8f, y + 7f, 200f, cellPaint)
            drawText(canvas, typeStr, MARGIN + 215f, y + 7f, 75f, cellMuted)
            if (p.balancePaise > 0L) {
                drawText(canvas, MoneyUtils.formatRupees(p.balancePaise), MARGIN + 295f, y + 7f, 108f, makeTextPaint(8.8f, COLOR_GAVE, true), Layout.Alignment.ALIGN_OPPOSITE)
            } else if (p.balancePaise < 0L) {
                drawText(canvas, MoneyUtils.formatRupees(-p.balancePaise), MARGIN + 408f, y + 7f, 106f, makeTextPaint(8.8f, COLOR_GOT, true), Layout.Alignment.ALIGN_OPPOSITE)
            } else {
                drawText(canvas, MoneyUtils.formatRupees(0L), MARGIN + 408f, y + 7f, 106f, cellMuted, Layout.Alignment.ALIGN_OPPOSITE)
            }
            y += rowH
            canvas.drawLine(MARGIN, y, MARGIN + CONTENT_W, y, linePaint)
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        val file = File(pdfCacheDir, "Khata_Summary_${TimeUtils.formatFileTimestamp(now)}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    suspend fun generateCashbookReport(
        bookName: String,
        periodLabel: String,
        entries: List<CashbookEntry>
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val now = System.currentTimeMillis()
        val resolvedBook = bookName.ifBlank { context.getString(R.string.app_name) }

        var totalGave = 0L
        var totalGot = 0L
        for (e in entries) {
            if (e.transaction.type == TransactionType.GAVE) {
                totalGave = MoneyUtils.safeAdd(totalGave, e.transaction.amountPaise)
            } else {
                totalGot = MoneyUtils.safeAdd(totalGot, e.transaction.amountPaise)
            }
        }

        val titlePaint = makeTextPaint(18f, COLOR_INK, bold = true)
        val subPaint = makeTextPaint(9.5f, COLOR_MUTED, bold = false)
        val sectionPaint = makeTextPaint(9.5f, COLOR_INK, bold = true)
        val cellPaint = makeTextPaint(8.5f, COLOR_INK, bold = false)
        val cellMuted = makeTextPaint(7.5f, COLOR_MUTED, bold = false)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BORDER; strokeWidth = 0.8f }
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_HEADER_BG }
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_CARD_BG }
        val stripeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_STRIPE }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ACCENT }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas
        var y = MARGIN

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(MARGIN, PAGE_H - 36f, PAGE_W - MARGIN, PAGE_H - 36f, linePaint)
            drawText(c, context.getString(R.string.pdf_footer_offline), MARGIN, PAGE_H - 28f, CONTENT_W * 0.7f, cellMuted)
            drawText(c, context.getString(R.string.pdf_page_number, pNum), MARGIN + CONTENT_W * 0.7f, PAGE_H - 28f, CONTENT_W * 0.3f, cellMuted, Layout.Alignment.ALIGN_OPPOSITE)
        }

        fun drawHeader(c: Canvas, top: Float): Float {
            val h = 24f
            c.drawRoundRect(RectF(MARGIN, top, MARGIN + CONTENT_W, top + h), 4f, 4f, headerBg)
            drawText(c, context.getString(R.string.pdf_col_date), MARGIN + 6f, top + 6f, 82f, sectionPaint)
            drawText(c, context.getString(R.string.pdf_col_party), MARGIN + 92f, top + 6f, 120f, sectionPaint)
            drawText(c, context.getString(R.string.pdf_col_details), MARGIN + 218f, top + 6f, 130f, sectionPaint)
            drawText(c, context.getString(R.string.you_gave_label), MARGIN + 354f, top + 6f, 76f, makeTextPaint(8.5f, COLOR_GAVE, true), Layout.Alignment.ALIGN_OPPOSITE)
            drawText(c, context.getString(R.string.you_got_label), MARGIN + 436f, top + 6f, 78f, makeTextPaint(8.5f, COLOR_GOT, true), Layout.Alignment.ALIGN_OPPOSITE)
            return top + h + 4f
        }

        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + 4f), 2f, 2f, accentPaint)
        y += 14f
        y += drawText(canvas, "$resolvedBook — ${context.getString(R.string.pdf_cashbook_title)}", MARGIN, y, CONTENT_W, titlePaint)
        y += drawText(canvas, "$periodLabel  •  ${context.getString(R.string.pdf_generated_on, TimeUtils.formatDateTime(now))}", MARGIN, y + 2f, CONTENT_W, subPaint)
        y += 14f

        val cardH = 54f
        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + cardH), 10f, 10f, cardBg)
        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + CONTENT_W, y + cardH), 10f, 10f, Paint(linePaint).apply { style = Paint.Style.STROKE })
        val half = CONTENT_W / 2f
        drawText(canvas, context.getString(R.string.pdf_total_gave), MARGIN + 14f, y + 9f, half - 24f, cellMuted)
        drawText(canvas, MoneyUtils.formatRupees(totalGave), MARGIN + 14f, y + 24f, half - 24f, makeTextPaint(14f, COLOR_GAVE, true))
        canvas.drawLine(MARGIN + half, y + 12f, MARGIN + half, y + cardH - 12f, linePaint)
        drawText(canvas, context.getString(R.string.pdf_total_got), MARGIN + half + 14f, y + 9f, half - 24f, cellMuted)
        drawText(canvas, MoneyUtils.formatRupees(totalGot), MARGIN + half + 14f, y + 24f, half - 24f, makeTextPaint(14f, COLOR_GOT, true))
        y += cardH + 16f

        y = drawHeader(canvas, y)
        entries.forEachIndexed { idx, e ->
            val tx = e.transaction
            val noteText = tx.note.ifBlank { "—" }
            val noteLayout = buildLayout(noteText, 130f, cellPaint)
            val rowH = maxOf(26f, noteLayout.height.toFloat() + 12f)
            if (y + rowH > PAGE_H - 52f) {
                drawFooter(canvas, pageNum)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                canvas = page.canvas
                y = drawHeader(canvas, MARGIN)
            }
            if (idx % 2 == 1) canvas.drawRect(MARGIN, y, MARGIN + CONTENT_W, y + rowH, stripeBg)

            drawText(canvas, TimeUtils.formatShortDate(tx.timestampMillis), MARGIN + 6f, y + 6f, 82f, cellPaint)
            drawText(canvas, e.partyName, MARGIN + 92f, y + 6f, 120f, cellPaint)
            canvas.save()
            canvas.translate(MARGIN + 218f, y + 6f)
            noteLayout.draw(canvas)
            canvas.restore()

            if (tx.type == TransactionType.GAVE) {
                drawText(canvas, MoneyUtils.formatRupees(tx.amountPaise), MARGIN + 354f, y + 6f, 76f, makeTextPaint(8.5f, COLOR_GAVE, true), Layout.Alignment.ALIGN_OPPOSITE)
            } else {
                drawText(canvas, MoneyUtils.formatRupees(tx.amountPaise), MARGIN + 436f, y + 6f, 78f, makeTextPaint(8.5f, COLOR_GOT, true), Layout.Alignment.ALIGN_OPPOSITE)
            }
            y += rowH
            canvas.drawLine(MARGIN, y, MARGIN + CONTENT_W, y, linePaint)
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        val file = File(pdfCacheDir, "Khata_Cashbook_${TimeUtils.formatFileTimestamp(now)}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    suspend fun copyFileToUri(file: File, destUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(destUri)
                ?: error("Cannot open destination URI")
            out.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            }
            Unit
        }
    }

    private fun makeTextPaint(sizeSp: Float, color: Int, bold: Boolean): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = sizeSp
            this.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    private fun buildLayout(
        text: String,
        width: Float,
        paint: TextPaint,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout {
        val w = width.toInt().coerceAtLeast(1)
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, w)
            .setAlignment(alignment)
            .setIncludePad(false)
            .setLineSpacing(1.5f, 1.0f)
            .build()
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        val layout = buildLayout(text, width, paint, alignment)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    companion object {
        // A4 at 72 dpi
        private const val PAGE_W = 595
        private const val PAGE_H = 842
        private const val MARGIN = 36f
        private const val CONTENT_W = PAGE_W - MARGIN * 2

        private val COLOR_INK = Color.parseColor("#0F172A")
        private val COLOR_MUTED = Color.parseColor("#64748B")
        private val COLOR_BORDER = Color.parseColor("#E2E8F0")
        private val COLOR_HEADER_BG = Color.parseColor("#EEF2FF")
        private val COLOR_CARD_BG = Color.parseColor("#F8FAFC")
        private val COLOR_STRIPE = Color.parseColor("#F8FAFC")
        private val COLOR_ACCENT = Color.parseColor("#2563EB")
        private val COLOR_GAVE = Color.parseColor("#D92D4A")
        private val COLOR_GOT = Color.parseColor("#0D9468")
    }
}
