package com.smartschool.attendance.core.export

import com.smartschool.attendance.core.util.CalendarUtils
import com.smartschool.attendance.domain.model.MonthlyClassReport
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Spec-compliant OpenXML (.xlsx) generator using java.util.zip.ZipOutputStream.
 * Zero Apache POI dependency (0 MB bloat, works reliably across Android API 26–35).
 *
 * Output layout mirrors ATTENDNC_FORMAT_ce706755.bmp:
 * - Row 1: merged D1:<lastCol>1 -> "CLASS: [Name]  |  [MONTH YEAR]"
 * - Row 2: thin spacer row
 * - Row 3: S. No | NAME | Des. | 1 .. [actual days in month] | Total Present | FEE DEPOSIT
 *          (Sunday day headers shaded #BFBFBF; regular headers #D9D9D9)
 * - Rows 4..N: student rows with short designation codes (MON, STU, HBY, HGR), P/A/H/L day cells,
 *              Total Present (0.0), and Fee Deposit (integer INR).
 * - Final row: TOTAL with Excel =SUM(...) formulas for Total Present and FEE DEPOSIT.
 * - Page setup: A4 Landscape, Fit 1 page wide.
 */
object XlsxExporter {

    fun writeToStream(report: MonthlyClassReport, outputStream: OutputStream) {
        ZipOutputStream(outputStream).use { zip ->
            writeEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeEntry(zip, "_rels/.rels", rootRelsXml())
            writeEntry(zip, "xl/workbook.xml", workbookXml(safeSheetName(report.schoolClass.name)))
            writeEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeEntry(zip, "xl/styles.xml", stylesXml())
            writeEntry(zip, "xl/worksheets/sheet1.xml", worksheetXml(report))
        }
    }

    internal fun buildWorksheetXmlForTest(report: MonthlyClassReport): String = worksheetXml(report)

    private fun writeEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun safeSheetName(name: String): String =
        name.replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim().take(31).ifEmpty { "Attendance" }

    private fun colLetter(zeroBasedIndex: Int): String {
        var idx = zeroBasedIndex
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.insert(0, ('A'.code + (idx % 26)).toChar())
            idx = (idx / 26) - 1
        }
        return sb.toString()
    }

    private fun xmlEscape(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun worksheetXml(report: MonthlyClassReport): String {
        val days = report.daysInMonth
        val totalPresentColIdx = 3 + days
        val feeColIdx = 4 + days
        val lastColLetter = colLetter(feeColIdx)
        val totalPresentCol = colLetter(totalPresentColIdx)
        val feeCol = colLetter(feeColIdx)
        val titleText = "CLASS: ${report.schoolClass.name}  |  ${CalendarUtils.formatMonthTitleUpper(report.yearMonth)}"

        val sb = StringBuilder(16_384)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="3" topLeftCell="A4" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")

        // Column widths matching spreadsheet proportions
        sb.append("<cols>")
        sb.append("""<col min="1" max="1" width="5.5" customWidth="1"/>""")
        sb.append("""<col min="2" max="2" width="18" customWidth="1"/>""")
        sb.append("""<col min="3" max="3" width="6.5" customWidth="1"/>""")
        sb.append("""<col min="4" max="${3 + days}" width="3.8" customWidth="1"/>""")
        sb.append("""<col min="${totalPresentColIdx + 1}" max="${totalPresentColIdx + 1}" width="10.5" customWidth="1"/>""")
        sb.append("""<col min="${feeColIdx + 1}" max="${feeColIdx + 1}" width="12" customWidth="1"/>""")
        sb.append("</cols>")

        sb.append("<sheetData>")

        // Row 1: Title banner (merged D1:lastCol1, matching reference image)
        sb.append("""<row r="1" ht="26" customHeight="1">""")
        for (c in 0..2) {
            sb.append("""<c r="${colLetter(c)}1" s="0"/>""")
        }
        sb.append("""<c r="D1" s="1" t="inlineStr"><is><t>${xmlEscape(titleText)}</t></is></c>""")
        for (c in 4..feeColIdx) {
            sb.append("""<c r="${colLetter(c)}1" s="1"/>""")
        }
        sb.append("</row>")

        // Row 2: Thin spacer row
        sb.append("""<row r="2" ht="8" customHeight="1"/>""")

        // Row 3: Table headers
        sb.append("""<row r="3" ht="30" customHeight="1">""")
        sb.append(inlineStrCell("A3", "S.\nNo", 2))
        sb.append(inlineStrCell("B3", "NAME", 2))
        sb.append(inlineStrCell("C3", "Des.", 2))
        for (day in 1..days) {
            val style = if (report.sundayDays.contains(day)) 3 else 2
            sb.append("""<c r="${colLetter(2 + day)}3" s="$style"><v>$day</v></c>""")
        }
        sb.append(inlineStrCell("${totalPresentCol}3", "Total\nPresent", 2))
        sb.append(inlineStrCell("${feeCol}3", "FEE\nDEPOSIT", 2))
        sb.append("</row>")

        // Data rows (Rows 4 .. 3 + rows.size)
        val firstDataRow = 4
        report.rows.forEachIndexed { index, row ->
            val r = firstDataRow + index
            sb.append("""<row r="$r" ht="21" customHeight="1">""")
            sb.append("""<c r="A$r" s="4"><v>${row.serialNumber}</v></c>""")
            sb.append(inlineStrCell("B$r", row.student.name, 5))
            sb.append(inlineStrCell("C$r", row.student.designation.shortCode, 4))
            for (day in 1..days) {
                val status = row.dailyStatuses[day]?.code.orEmpty()
                val cellRef = "${colLetter(2 + day)}$r"
                if (status.isNotEmpty()) {
                    sb.append(inlineStrCell(cellRef, status, 4))
                } else {
                    sb.append("""<c r="$cellRef" s="4"/>""")
                }
            }
            val presentStr = String.format(Locale.US, "%.1f", row.totalPresent)
            sb.append("""<c r="$totalPresentCol$r" s="6"><v>$presentStr</v></c>""")
            sb.append("""<c r="$feeCol$r" s="7"><v>${row.totalFeeDepositInr}</v></c>""")
            sb.append("</row>")
        }

        // Final TOTAL row
        val lastDataRow = firstDataRow + report.rows.size - 1
        val totalRow = firstDataRow + report.rows.size
        sb.append("""<row r="$totalRow" ht="24" customHeight="1">""")
        sb.append("""<c r="A$totalRow" s="8"/>""")
        sb.append(inlineStrCell("B$totalRow", "TOTAL", 9))
        sb.append("""<c r="C$totalRow" s="8"/>""")
        for (day in 1..days) {
            sb.append("""<c r="${colLetter(2 + day)}$totalRow" s="8"/>""")
        }
        if (report.rows.isNotEmpty()) {
            val presentVal = String.format(Locale.US, "%.1f", report.grandTotalPresent)
            sb.append("""<c r="$totalPresentCol$totalRow" s="10"><f>SUM($totalPresentCol$firstDataRow:$totalPresentCol$lastDataRow)</f><v>$presentVal</v></c>""")
            sb.append("""<c r="$feeCol$totalRow" s="11"><f>SUM($feeCol$firstDataRow:$feeCol$lastDataRow)</f><v>${report.grandTotalFeeDepositInr}</v></c>""")
        } else {
            sb.append("""<c r="$totalPresentCol$totalRow" s="10"><v>0.0</v></c>""")
            sb.append("""<c r="$feeCol$totalRow" s="11"><v>0</v></c>""")
        }
        sb.append("</row>")
        sb.append("</sheetData>")

        sb.append("""<mergeCells count="1"><mergeCell ref="D1:${lastColLetter}1"/></mergeCells>""")
        sb.append("""<pageMargins left="0.25" right="0.25" top="0.35" bottom="0.35" header="0.2" footer="0.2"/>""")
        sb.append("""<pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="1"/>""")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun inlineStrCell(ref: String, text: String, styleId: Int): String =
        """<c r="$ref" s="$styleId" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(text)}</t></is></c>"""

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(sheetName: String): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="${xmlEscape(sheetName)}" sheetId="1" r:id="rId1"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <numFmts count="1">
            <numFmt numFmtId="164" formatCode="0.0"/>
          </numFmts>
          <fonts count="3">
            <font><sz val="10"/><name val="Calibri"/></font>
            <font><b/><sz val="10"/><name val="Calibri"/></font>
            <font><b/><sz val="13"/><name val="Calibri"/></font>
          </fonts>
          <fills count="5">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFEBEBEB"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFD9D9D9"/></patternFill></fill>
            <fill><patternFill patternType="solid"><fgColor rgb="FFBFBFBF"/></patternFill></fill>
          </fills>
          <borders count="3">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border>
              <left style="thin"><color rgb="FF000000"/></left>
              <right style="thin"><color rgb="FF000000"/></right>
              <top style="thin"><color rgb="FF000000"/></top>
              <bottom style="thin"><color rgb="FF000000"/></bottom>
              <diagonal/>
            </border>
            <border>
              <left style="medium"><color rgb="FF000000"/></left>
              <right style="medium"><color rgb="FF000000"/></right>
              <top style="medium"><color rgb="FF000000"/></top>
              <bottom style="medium"><color rgb="FF000000"/></bottom>
              <diagonal/>
            </border>
          </borders>
          <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
          <cellXfs count="12">
            <!-- 0: Plain -->
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
            <!-- 1: Title Banner -->
            <xf numFmtId="0" fontId="2" fillId="2" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 2: Header regular -->
            <xf numFmtId="0" fontId="1" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
            <!-- 3: Header Sunday darker -->
            <xf numFmtId="0" fontId="1" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 4: Data centered -->
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 5: Data left (NAME) -->
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
            <!-- 6: Total Present (0.0) -->
            <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 7: Fee Deposit integer -->
            <xf numFmtId="1" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 8: TOTAL empty cell -->
            <xf numFmtId="0" fontId="1" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1"/>
            <!-- 9: TOTAL label right -->
            <xf numFmtId="0" fontId="1" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
            <!-- 10: TOTAL present bold 0.0 -->
            <xf numFmtId="164" fontId="1" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
            <!-- 11: TOTAL fee bold integer -->
            <xf numFmtId="1" fontId="1" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
          </cellXfs>
        </styleSheet>
    """.trimIndent()
}
