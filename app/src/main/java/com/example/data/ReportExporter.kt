package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    private fun reportsDir(context: Context): File {
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun exportCsvAndShare(
        context: Context,
        businessName: String,
        periodLabel: String,
        summary: DashboardSummary,
        transactions: List<TransactionRecord>
    ): Result<Unit> = runCatching {
        val safeName = businessName.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "biashara" }
        val file = File(reportsDir(context), "${safeName}_report_${FormatUtils.todayIso()}.csv")
        val sb = StringBuilder()
        sb.appendLine("Biashara Yangu Report,$businessName,$periodLabel")
        sb.appendLine("Total Income,${summary.totalIncome}")
        sb.appendLine("Total Expenses,${summary.totalExpense}")
        sb.appendLine("Profit/Loss,${summary.profitLoss}")
        sb.appendLine("Capital,${summary.totalCapital}")
        sb.appendLine("Assets,${summary.totalAssets}")
        sb.appendLine("Liabilities,${summary.totalLiabilities}")
        sb.appendLine("Cash Balance,${summary.cashBalance}")
        sb.appendLine("Net Worth,${summary.netWorth}")
        sb.appendLine()
        sb.appendLine("Date,Type,Category,PaymentMethod,Amount(TZS),Note")
        transactions.forEach { tx ->
            val note = (tx.note ?: "").replace("\"", "'")
            sb.appendLine("${tx.date},${tx.type},\"${tx.category}\",\"${tx.paymentMethod}\",${tx.amount},\"$note\"")
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        shareFile(context, file, "text/csv", "Share CSV Report")
    }

    fun exportPdfAndShare(
        context: Context,
        businessName: String,
        periodLabel: String,
        summary: DashboardSummary,
        transactions: List<TransactionRecord>,
        strings: BiasharaStrings
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0B6B53")
            textSize = 22f
            isFakeBoldText = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 12f
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0F1F1B")
            textSize = 14f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 11f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD9D4")
            strokeWidth = 1f
        }

        var y = 56f
        canvas.drawText("${strings.appName} — $businessName", 40f, y, titlePaint)
        y += 22f
        canvas.drawText("${strings.reports}: $periodLabel (${FormatUtils.todayIso()})", 40f, y, subtitlePaint)
        y += 18f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 28f

        val rows = listOf(
            strings.income to FormatUtils.formatTzs(summary.totalIncome),
            strings.expense to FormatUtils.formatTzs(summary.totalExpense),
            (if (summary.profitLoss >= 0) strings.profit else strings.loss) to FormatUtils.formatTzs(summary.profitLoss),
            strings.profitMargin to "${String.format("%.1f", summary.profitMarginPercent)}%",
            strings.capital to FormatUtils.formatTzs(summary.totalCapital),
            strings.assets to FormatUtils.formatTzs(summary.totalAssets),
            strings.liabilities to FormatUtils.formatTzs(summary.totalLiabilities),
            strings.cashBalance to FormatUtils.formatTzs(summary.cashBalance),
            strings.netWorth to FormatUtils.formatTzs(summary.netWorth)
        )
        rows.forEach { (label, value) ->
            canvas.drawText(label, 40f, y, bodyPaint)
            canvas.drawText(value, 360f, y, sectionPaint)
            y += 22f
        }

        y += 12f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 26f
        canvas.drawText("${strings.navTx} (${transactions.size})", 40f, y, sectionPaint)
        y += 20f

        transactions.take(22).forEach { tx ->
            if (y > 800f) return@forEach
            val typeTag = if (tx.type == "income") "+" else "-"
            val text = "${tx.date}  |  ${tx.category} (${tx.paymentMethod})  |  $typeTag${FormatUtils.formatTzs(tx.amount)}"
            canvas.drawText(text, 40f, y, bodyPaint)
            y += 18f
        }

        doc.finishPage(page)
        val safeName = businessName.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "biashara" }
        val file = File(reportsDir(context), "${safeName}_report_${FormatUtils.todayIso()}.pdf")
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()

        shareFile(context, file, "application/pdf", "Share PDF Report")
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
