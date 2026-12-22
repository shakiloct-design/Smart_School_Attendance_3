package com.smartschool.attendance.core.export

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.smartschool.attendance.core.util.CalendarUtils
import com.smartschool.attendance.domain.model.MonthlyClassReport
import java.io.OutputStream
import java.util.Locale

/**
 * Generates a crisp vector A4 Landscape PDF report (842 x 595 pt) matching
 * the spreadsheet layout of ATTENDNC_FORMAT_ce706755.bmp.
 * Handles multi-page pagination automatically for large class rosters.
 */
object PdfExporter {

    private const val PAGE_WIDTH = 842
    private const val PAGE_HEIGHT = 595
    private const val MARGIN_H = 18f
    private const val MARGIN_V = 22f

    fun writeToStream(report: MonthlyClassReport, outputStream: OutputStream) {
        val document = PdfDocument()
        val days = report.daysInMonth
        val usableWidth = PAGE_WIDTH - MARGIN_H * 2f

        val colSno = 24f
        val colName = 98f
        val colDes = 30f
        val colPresent = 48f
        val colFee = 54f
        val colDay = (usableWidth - (colSno + colName + colDes + colPresent + colFee)) / days

        val headerHeight = 28f
        val rowHeight = 18f
        val titleHeight = 26f
        val rowsPerPage = ((PAGE_HEIGHT - MARGIN_V * 2f - titleHeight - 8f - headerHeight) / rowHeight).toInt()
            .coerceAtLeast(10)

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }
        val titleFill = Paint().apply { color = Color.rgb(235, 235, 235) }
        val headerFill = Paint().apply { color = Color.rgb(217, 217, 217) }
        val sundayFill = Paint().apply { color = Color.rgb(191, 191, 191) }

        val titleText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 6.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 6.8f
            typeface = Typeface.SANS_SERIF
            textAlign = Paint.Align.CENTER
        }
        val bodyLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 6.8f
            typeface = Typeface.SANS_SERIF
            textAlign = Paint.Align.LEFT
        }
        val bodyBoldCenter = Paint(bodyCenter).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyBoldRight = Paint(bodyBoldCenter).apply {
            textAlign = Paint.Align.RIGHT
        }

        val chunks = if (report.rows.isEmpty()) listOf(emptyList()) else report.rows.chunked(rowsPerPage)

        chunks.forEachIndexed { pageIndex, pageRows ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            var y = MARGIN_V

            // Title row starting at day column D (matches reference spreadsheet)
            val titleX = MARGIN_H + colSno + colName + colDes
            val titleRect = RectF(titleX, y, MARGIN_H + usableWidth, y + titleHeight)
            canvas.drawRect(titleRect, titleFill)
            canvas.drawRect(titleRect, borderPaint)
            val banner = "CLASS: ${report.schoolClass.name}  |  ${CalendarUtils.formatMonthTitleUpper(report.yearMonth)}"
            canvas.drawText(banner, titleRect.centerX(), titleRect.centerY() + 4f, titleText)

            y += titleHeight + 6f

            // Header row
            var x = MARGIN_H
            fun drawHeaderCell(width: Float, label: String, isSunday: Boolean = false) {
                val rect = RectF(x, y, x + width, y + headerHeight)
                canvas.drawRect(rect, if (isSunday) sundayFill else headerFill)
                canvas.drawRect(rect, borderPaint)
                val lines = label.split("\n")
                val lineHeight = 8.2f
                val startY = rect.centerY() - ((lines.size - 1) * lineHeight) / 2f + 2.5f
                lines.forEachIndexed { i, line ->
                    canvas.drawText(line, rect.centerX(), startY + i * lineHeight, headerText)
                }
                x += width
            }

            drawHeaderCell(colSno, "S.\nNo")
            drawHeaderCell(colName, "NAME")
            drawHeaderCell(colDes, "Des.")
            for (day in 1..days) {
                drawHeaderCell(colDay, day.toString(), report.sundayDays.contains(day))
            }
            drawHeaderCell(colPresent, "Total\nPresent")
            drawHeaderCell(colFee, "FEE\nDEPOSIT")

            y += headerHeight

            // Student rows
            pageRows.forEach { row ->
                x = MARGIN_H
                fun drawCell(width: Float, text: String, paint: Paint, leftPad: Float = 0f) {
                    val rect = RectF(x, y, x + width, y + rowHeight)
                    canvas.drawRect(rect, borderPaint)
                    if (text.isNotEmpty()) {
                        val tx = when (paint.textAlign) {
                            Paint.Align.LEFT -> rect.left + leftPad
                            Paint.Align.RIGHT -> rect.right - 4f
                            else -> rect.centerX()
                        }
                        canvas.drawText(text, tx, rect.centerY() + 2.5f, paint)
                    }
                    x += width
                }

                drawCell(colSno, row.serialNumber.toString(), bodyCenter)
                drawCell(colName, row.student.name.take(20), bodyLeft, leftPad = 4f)
                drawCell(colDes, row.student.designation.shortCode, bodyCenter)
                for (day in 1..days) {
                    drawCell(colDay, row.dailyStatuses[day]?.code.orEmpty(), bodyCenter)
                }
                drawCell(colPresent, String.format(Locale.US, "%.1f", row.totalPresent), bodyCenter)
                drawCell(colFee, row.totalFeeDepositInr.toString(), bodyCenter)
                y += rowHeight
            }

            // Final TOTAL row on last page
            if (pageIndex == chunks.lastIndex) {
                x = MARGIN_H
                canvas.drawRect(x, y, x + colSno, y + rowHeight, borderPaint)
                x += colSno

                val totalLabelRect = RectF(x, y, x + colName, y + rowHeight)
                canvas.drawRect(totalLabelRect, borderPaint)
                canvas.drawText("TOTAL", totalLabelRect.right - 4f, totalLabelRect.centerY() + 2.5f, bodyBoldRight)
                x += colName

                canvas.drawRect(x, y, x + colDes, y + rowHeight, borderPaint)
                x += colDes

                for (day in 1..days) {
                    canvas.drawRect(x, y, x + colDay, y + rowHeight, borderPaint)
                    x += colDay
                }

                val presentRect = RectF(x, y, x + colPresent, y + rowHeight)
                canvas.drawRect(presentRect, borderPaint)
                canvas.drawText(
                    String.format(Locale.US, "%.1f", report.grandTotalPresent),
                    presentRect.centerX(),
                    presentRect.centerY() + 2.5f,
                    bodyBoldCenter
                )
                x += colPresent

                val feeRect = RectF(x, y, x + colFee, y + rowHeight)
                canvas.drawRect(feeRect, borderPaint)
                canvas.drawText(
                    report.grandTotalFeeDepositInr.toString(),
                    feeRect.centerX(),
                    feeRect.centerY() + 2.5f,
                    bodyBoldCenter
                )
            }

            // Quiet footer line (no Aadhaar data ever appears here)
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 6.5f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                "Page ${pageIndex + 1} of ${chunks.size}  •  Generated offline by Smart School Attendance",
                PAGE_WIDTH - MARGIN_H,
                PAGE_HEIGHT - 8f,
                footerPaint
            )

            document.finishPage(page)
        }

        document.writeTo(outputStream)
        document.close()
    }
}
