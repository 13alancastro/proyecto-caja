package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.DailyRecord
import com.example.ui.components.CurrencyUtils
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    fun generateAndSharePdf(
        context: Context,
        userName: String,
        records: List<DailyRecord>,
        filterLabel: String
    ): Result<File> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestampName = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val pdfFile = File(exportDir, "Reporte_Caja_$timestampName.pdf")

            val document = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 36f
            val contentWidth = pageWidth - margin * 2

            val headerPaint = Paint().apply {
                color = Color.rgb(12, 107, 79)
                style = Paint.Style.FILL
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subtitlePaint = Paint().apply {
                color = Color.rgb(220, 245, 236)
                textSize = 11f
                isAntiAlias = true
            }
            val cardBgPaint = Paint().apply {
                color = Color.rgb(244, 248, 246)
                style = Paint.Style.FILL
            }
            val borderPaint = Paint().apply {
                color = Color.rgb(212, 224, 219)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val labelPaint = Paint().apply {
                color = Color.rgb(77, 94, 88)
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val valuePaint = Paint().apply {
                color = Color.rgb(16, 24, 22)
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val tableHeaderBgPaint = Paint().apply {
                color = Color.rgb(232, 240, 237)
                style = Paint.Style.FILL
            }
            val rowTextPaint = Paint().apply {
                color = Color.rgb(24, 34, 31)
                textSize = 10f
                isAntiAlias = true
            }
            val rowBoldPaint = Paint().apply {
                color = Color.rgb(12, 107, 79)
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val footerPaint = Paint().apply {
                color = Color.rgb(120, 134, 129)
                textSize = 9f
                isAntiAlias = true
            }

            val totalCash = records.sumOf { it.cashCents }
            val totalCoins = records.sumOf { it.coinsCents }
            val totalWallet = records.sumOf { it.walletCents }
            val grandTotal = records.sumOf { it.totalCents }
            val generatedAt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas = page.canvas

            // Top Banner
            canvas.drawRoundRect(margin, margin, pageWidth - margin, margin + 78f, 12f, 12f, headerPaint)
            canvas.drawText("Caja — Reporte de Historial", margin + 18f, margin + 32f, titlePaint)
            canvas.drawText(
                "Titular: $userName  |  Periodo: $filterLabel  |  Generado: $generatedAt",
                margin + 18f,
                margin + 54f,
                subtitlePaint
            )

            var y = margin + 96f

            // Summary Row (4 Boxes)
            val boxWidth = (contentWidth - 24f) / 4f
            val summaryItems = listOf(
                "Efectivo Caja" to CurrencyUtils.formatCents(totalCash),
                "Monedas" to CurrencyUtils.formatCents(totalCoins),
                "Wallet" to CurrencyUtils.formatCents(totalWallet),
                "Total General" to CurrencyUtils.formatCents(grandTotal)
            )
            summaryItems.forEachIndexed { idx, (label, value) ->
                val left = margin + idx * (boxWidth + 8f)
                val right = left + boxWidth
                canvas.drawRoundRect(left, y, right, y + 54f, 8f, 8f, cardBgPaint)
                canvas.drawRoundRect(left, y, right, y + 54f, 8f, 8f, borderPaint)
                canvas.drawText(label, left + 10f, y + 18f, labelPaint)
                canvas.drawText(value, left + 10f, y + 40f, valuePaint)
            }

            y += 74f

            fun drawTableHeader(targetY: Float): Float {
                canvas.drawRect(margin, targetY, pageWidth - margin, targetY + 24f, tableHeaderBgPaint)
                canvas.drawText("Fecha", margin + 8f, targetY + 16f, labelPaint)
                canvas.drawText("Caja", margin + 115f, targetY + 16f, labelPaint)
                canvas.drawText("Monedas", margin + 205f, targetY + 16f, labelPaint)
                canvas.drawText("Wallet", margin + 295f, targetY + 16f, labelPaint)
                canvas.drawText("Total Día", margin + 385f, targetY + 16f, labelPaint)
                canvas.drawText("Estado", margin + 468f, targetY + 16f, labelPaint)
                return targetY + 28f
            }

            y = drawTableHeader(y)

            val sortedRecords = records.sortedByDescending { it.dateKey }
            if (sortedRecords.isEmpty()) {
                canvas.drawText("No hay registros guardados en el periodo seleccionado.", margin + 8f, y + 18f, rowTextPaint)
            } else {
                for (record in sortedRecords) {
                    val rowHeight = if (record.note.isNotBlank()) 34f else 22f
                    if (y + rowHeight > pageHeight - 50f) {
                        canvas.drawText("Página $pageNumber", pageWidth - margin - 48f, pageHeight - 22f, footerPaint)
                        document.finishPage(page)
                        pageNumber++
                        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                        canvas = page.canvas
                        y = drawTableHeader(margin)
                    }

                    canvas.drawText(CurrencyUtils.formatShortDateDisplay(record.dateKey), margin + 8f, y + 14f, rowTextPaint)
                    canvas.drawText(CurrencyUtils.formatCents(record.cashCents), margin + 115f, y + 14f, rowTextPaint)
                    canvas.drawText(CurrencyUtils.formatCents(record.coinsCents), margin + 205f, y + 14f, rowTextPaint)
                    canvas.drawText(CurrencyUtils.formatCents(record.walletCents), margin + 295f, y + 14f, rowTextPaint)
                    canvas.drawText(CurrencyUtils.formatCents(record.totalCents), margin + 385f, y + 14f, rowBoldPaint)
                    canvas.drawText(
                        if (record.savedToHistory) "Cerrado" else "Abierto",
                        margin + 468f,
                        y + 14f,
                        rowTextPaint
                    )
                    if (record.note.isNotBlank()) {
                        canvas.drawText("Nota: ${record.note.take(75)}", margin + 12f, y + 27f, footerPaint)
                    }
                    canvas.drawLine(margin, y + rowHeight - 2f, pageWidth - margin, y + rowHeight - 2f, borderPaint)
                    y += rowHeight
                }
            }

            canvas.drawText("Página $pageNumber • Generado por Caja", margin, pageHeight - 22f, footerPaint)
            document.finishPage(page)

            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }
            document.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Reporte de Caja - $filterLabel")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Exportar o compartir PDF de Caja").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)

            Result.success(pdfFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
