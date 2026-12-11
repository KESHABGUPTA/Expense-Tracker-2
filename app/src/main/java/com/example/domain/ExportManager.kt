package com.example.domain

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.firebase.ExpenseWithCategory
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption
import com.example.data.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportManager {

    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
    private val displayDateFmt = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    suspend fun exportCsv(
        context: Context,
        targetUri: Uri,
        expenses: List<ExpenseWithCategory>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
                    writer.appendLine(
                        "Date,Time,Title,Category,Amount (INR),Currency,Payment Mode,Tags,Expense Type,Split,Split With,Owed Amount (INR),Settled,Notes"
                    )
                    expenses.forEach { item ->
                        val e = item.expense
                        val d = Date(e.timestampMillis)
                        val row = listOf(
                            dateFmt.format(d),
                            timeFmt.format(d),
                            e.title.ifBlank { item.category.name },
                            item.category.name,
                            String.format(Locale.US, "%.2f", e.amount),
                            CurrencyOption.INR.code,
                            e.paymentMode,
                            e.tagsCsv,
                            if (e.recurring) "Recurring / Fixed" else "Variable",
                            if (e.split) "Yes" else "No",
                            e.splitWith,
                            String.format(Locale.US, "%.2f", e.splitOwedAmount),
                            if (e.split) (if (e.splitSettled) "Yes" else "Pending") else "",
                            e.notes
                        ).joinToString(",") { escapeCsv(it) }
                        writer.appendLine(row)
                    }
                    writer.flush()
                }
            } ?: error("Unable to open output stream for CSV export")
            expenses.size
        }
    }

    suspend fun exportPdf(
        context: Context,
        targetUri: Uri,
        expenses: List<ExpenseWithCategory>,
        analytics: AnalyticsSnapshot,
        prefs: UserPreferences
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val pdf = PdfDocument()
            val pageWidth = 595 // A4 width in pt
            val pageHeight = 842 // A4 height in pt
            val margin = 40f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F3D36")
                textSize = 20f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#475569")
                textSize = 10f
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F766E")
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 9.5f
            }
            val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F1F5F9")
            }

            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            var page = pdf.startPage(pageInfo)
            var canvas: Canvas = page.canvas
            var y = margin + 12f

            fun newPageIfNeeded(requiredSpace: Float) {
                if (y + requiredSpace > pageHeight - margin) {
                    pdf.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = margin + 12f
                }
            }

            // Header
            canvas.drawText("CampusLedger — Student Expense Report", margin, y, titlePaint)
            y += 18f
            canvas.drawText(
                "${prefs.studentName} • ${prefs.universityName} • Generated ${displayDateFmt.format(Date())}",
                margin,
                y,
                subPaint
            )
            y += 14f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 20f

            // KPI Summary Box (INR locked)
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + 66f, 8f, 8f, cardBgPaint)
            val colW = (pageWidth - margin * 2) / 4f
            val kpis = listOf(
                "Month Spent" to CurrencyFormatter.format(analytics.totalSpentMonth, CurrencyOption.INR),
                "Fixed Bills" to CurrencyFormatter.format(analytics.recurringMonthlyTotal, CurrencyOption.INR),
                "Var. Remaining" to CurrencyFormatter.format(analytics.remainingVariableBudget, CurrencyOption.INR),
                "Safe / Day" to CurrencyFormatter.format(analytics.dailySafeToSpend, CurrencyOption.INR)
            )
            kpis.forEachIndexed { idx, (label, value) ->
                val x = margin + 12f + idx * colW
                canvas.drawText(label, x, y + 24f, subPaint)
                canvas.drawText(value, x, y + 46f, boldBodyPaint)
            }
            y += 86f

            // Smart Insights
            analytics.burnRate?.let { burn ->
                canvas.drawText("Smart Insights", margin, y, sectionPaint)
                y += 16f
                canvas.drawText("• ${burn.detail}", margin, y, bodyPaint)
                y += 14f
            }
            analytics.weekendVsWeekday?.let { ww ->
                canvas.drawText("• ${ww.summary}", margin, y, bodyPaint)
                y += 18f
            }

            // Category Breakdown
            if (analytics.categoryBreakdown.isNotEmpty()) {
                newPageIfNeeded(60f)
                canvas.drawText("Category Breakdown (This Month)", margin, y, sectionPaint)
                y += 16f
                analytics.categoryBreakdown.forEach { cat ->
                    newPageIfNeeded(18f)
                    val catLabel = if (cat.hasRecurring) "${cat.category.name} [Recurring / Fixed]" else cat.category.name
                    canvas.drawText(catLabel.take(36), margin, y, bodyPaint)
                    canvas.drawText(
                        String.format(Locale.US, "%.1f%%", cat.percentageOfTotal),
                        margin + 230f,
                        y,
                        bodyPaint
                    )
                    canvas.drawText(
                        CurrencyFormatter.format(cat.spent, CurrencyOption.INR),
                        margin + 320f,
                        y,
                        boldBodyPaint
                    )
                    y += 15f
                }
                y += 12f
            }

            // Filtered Expense Ledger Table
            newPageIfNeeded(50f)
            canvas.drawText("Expense Entries (${expenses.size}) — Currency: INR (₹)", margin, y, sectionPaint)
            y += 16f
            canvas.drawText("Date", margin, y, boldBodyPaint)
            canvas.drawText("Title / Category", margin + 76f, y, boldBodyPaint)
            canvas.drawText("Mode", margin + 300f, y, boldBodyPaint)
            canvas.drawText("Amount", margin + 430f, y, boldBodyPaint)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f

            expenses.forEach { item ->
                newPageIfNeeded(18f)
                val e = item.expense
                canvas.drawText(dateFmt.format(Date(e.timestampMillis)), margin, y, bodyPaint)
                val fixedTag = if (e.recurring) " [Fixed]" else ""
                val titleText = (e.title.ifBlank { item.category.name }).take(24)
                canvas.drawText("$titleText (${item.category.name})$fixedTag".take(40), margin + 76f, y, bodyPaint)
                canvas.drawText(e.paymentMode.take(14), margin + 300f, y, bodyPaint)
                canvas.drawText(
                    CurrencyFormatter.format(e.amount, CurrencyOption.INR),
                    margin + 430f,
                    y,
                    boldBodyPaint
                )
                y += 15f
            }

            pdf.finishPage(page)

            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                pdf.writeTo(out)
            } ?: error("Unable to open output stream for PDF export")
            pdf.close()
            expenses.size
        }
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(",") || cleaned.contains("\"")) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }
}
