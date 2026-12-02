package com.example.export

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.engine.Form24HalfYearSummary
import com.example.engine.MusterSummary
import com.example.engine.PayrollCalculationEngine
import com.example.engine.WageRowCalculation
import com.example.model.Company
import com.example.model.Employee
import com.example.model.HolidayEntry
import com.example.model.LeaveLedgerEntry
import com.example.model.LeaveSettings
import com.example.model.OvertimeEntry
import com.example.model.RateRevision
import com.example.model.StatutoryRecord
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedCell(
    val ref: String,
    val value: String,
    val formula: String? = null
)

data class ImportedSheetPreview(
    val sheetName: String,
    val rowCount: Int,
    val formulaCellCount: Int,
    val headers: List<String>,
    val sampleRows: List<List<ImportedCell>>,
    val mappedTarget: String,
    val warnings: List<String>
)

data class WorkbookImportPreview(
    val fileName: String,
    val detectedSheets: List<ImportedSheetPreview>,
    val parsedEmployees: List<Employee>,
    val parsedHolidays: List<HolidayEntry>,
    val duplicateWarnings: List<String>,
    val rowErrors: List<String>
)

/**
 * Pure-Kotlin OOXML (.xlsx) Workbook Reader (Import Wizard) and Multi-Sheet Writer (Export).
 * Preserves source sheet names, column order, raw values, and distinguishes formula (<f>) cells.
 * Zero storage permissions required — operates strictly on SAF ContentResolver URIs.
 */
object ExcelWorkbookEngine {

    fun inspectXlsxOrCsv(
        context: Context,
        uri: Uri,
        fileName: String,
        existingEmployeeCodes: Set<String>
    ): WorkbookImportPreview {
        val stream = context.contentResolver.openInputStream(uri)
            ?: return WorkbookImportPreview(fileName, emptyList(), emptyList(), emptyList(), emptyList(), listOf("Unable to open selected file"))

        return stream.use { input ->
            if (fileName.lowercase().endsWith(".csv")) {
                parseCsvPreview(input, fileName, existingEmployeeCodes)
            } else {
                parseXlsxPreview(input, fileName, existingEmployeeCodes)
            }
        }
    }

    private fun parseCsvPreview(
        input: InputStream,
        fileName: String,
        existingCodes: Set<String>
    ): WorkbookImportPreview {
        val lines = input.bufferedReader().readLines().filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return WorkbookImportPreview(fileName, emptyList(), emptyList(), emptyList(), emptyList(), listOf("CSV file is empty"))
        }
        val headers = lines.first().split(",").map { it.trim().trim('"') }
        val rows = lines.drop(1).mapIndexed { rIdx, line ->
            line.split(",").mapIndexed { cIdx, v ->
                val clean = v.trim().trim('"')
                ImportedCell(
                    ref = "${colLetter(cIdx)}${rIdx + 2}",
                    value = clean,
                    formula = if (clean.startsWith("=")) clean else null
                )
            }
        }
        val (emps, dups, errs) = extractEmployeesFromRows(headers, rows, existingCodes)
        val preview = ImportedSheetPreview(
            sheetName = fileName.substringBeforeLast('.'),
            rowCount = rows.size,
            formulaCellCount = rows.sumOf { r -> r.count { it.formula != null } },
            headers = headers,
            sampleRows = rows.take(8),
            mappedTarget = if (emps.isNotEmpty()) "Employee Master" else "Custom Table",
            warnings = dups + errs
        )
        return WorkbookImportPreview(fileName, listOf(preview), emps, emptyList(), dups, errs)
    }

    private fun parseXlsxPreview(
        input: InputStream,
        fileName: String,
        existingCodes: Set<String>
    ): WorkbookImportPreview {
        val zipEntries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val baos = ByteArrayOutputStream()
                    zis.copyTo(baos)
                    zipEntries[entry.name] = baos.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        if (zipEntries.isEmpty()) {
            return WorkbookImportPreview(fileName, emptyList(), emptyList(), emptyList(), emptyList(), listOf("File is not a valid .xlsx OOXML archive"))
        }

        val sharedStrings = zipEntries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetNames = zipEntries["xl/workbook.xml"]?.let { parseWorkbookSheetNames(it) } ?: emptyList()

        val previews = mutableListOf<ImportedSheetPreview>()
        val extractedEmployees = mutableListOf<Employee>()
        val extractedHolidays = mutableListOf<HolidayEntry>()
        val duplicates = mutableListOf<String>()
        val errors = mutableListOf<String>()

        val sheetFiles = zipEntries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sortedBy { it.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: 999 }

        sheetFiles.forEachIndexed { idx, path ->
            val sheetName = sheetNames.getOrElse(idx) { "Sheet${idx + 1}" }
            val bytes = zipEntries[path] ?: return@forEachIndexed
            val parsedRows = parseWorksheetXml(bytes, sharedStrings)
            val headers = parsedRows.firstOrNull { row -> row.any { it.value.isNotBlank() } }
                ?.map { it.value } ?: emptyList()
            val dataRows = if (parsedRows.size > 1) parsedRows.drop(1) else emptyList()
            val formulaCount = parsedRows.sumOf { row -> row.count { it.formula != null } }

            val mappedTarget = mapSheetToModule(sheetName)
            val sheetWarnings = mutableListOf<String>()

            if (sheetName.contains("Wage", true) || sheetName.contains("Muster", true) || sheetName.contains("Employee", true) || sheetName.contains("Adult", true)) {
                val (emps, dups, errs) = extractEmployeesFromRows(headers, dataRows, existingCodes + extractedEmployees.map { it.employeeCode })
                extractedEmployees.addAll(emps)
                duplicates.addAll(dups)
                errors.addAll(errs)
                sheetWarnings.addAll(dups)
            }
            if (sheetName.contains("Holiday", true)) {
                extractedHolidays.addAll(extractHolidaysFromRows(dataRows))
            }

            previews.add(
                ImportedSheetPreview(
                    sheetName = sheetName,
                    rowCount = dataRows.size,
                    formulaCellCount = formulaCount,
                    headers = headers.take(12),
                    sampleRows = dataRows.take(5),
                    mappedTarget = mappedTarget,
                    warnings = sheetWarnings
                )
            )
        }

        return WorkbookImportPreview(
            fileName = fileName,
            detectedSheets = previews,
            parsedEmployees = extractedEmployees,
            parsedHolidays = extractedHolidays,
            duplicateWarnings = duplicates.distinct(),
            rowErrors = errors.distinct()
        )
    }

    private fun mapSheetToModule(sheetName: String): String {
        val lower = sheetName.lowercase()
        return when {
            lower.contains("control") -> "Control Period"
            lower.contains("muster") -> "Muster Roll (Form XVI)"
            lower.contains("wage") -> "Wage Register (Form XVII)"
            lower.contains("holiday") -> "Holiday List"
            lower.contains("skilled") -> "Skilled Rates"
            lower.contains("rate") -> "Rates Settings"
            lower.contains("overtime") -> "Overtime Register (Form XXIII)"
            lower.contains("equal") || lower.contains("form b") -> "Equal Remuneration Form B"
            lower.contains("adult") -> "Adult Workers Register (Form 12)"
            lower.contains("advance") -> "Advance Register (Form XXII)"
            lower.contains("fine") -> "Fine Register (Form XXI)"
            lower.contains("deduction") -> "Deduction Register (Form XX)"
            lower.contains("accident") -> "Accident Book (ESIC Reg 66)"
            lower.contains("slip") -> "Slip Details (Restricted)"
            lower.contains("leave settings") -> "Leave Settings"
            lower.startsWith("leave") -> "Form No. 15 Leave Ledger (Dynamic)"
            lower.contains("xv") && !lower.contains("xxiv") -> "Form XV Certificates"
            lower.contains("xiv") -> "Form XIV Employment Card"
            lower.contains("xxiv calc") -> "Form XXIV Calc"
            lower.contains("xxiv") -> "Form XXIV Return"
            else -> "Dynamic Wage Slip (Form XIX)"
        }
    }

    private fun extractEmployeesFromRows(
        headers: List<String>,
        rows: List<List<ImportedCell>>,
        existingCodes: Set<String>
    ): Triple<List<Employee>, List<String>, List<String>> {
        val codeIdx = headers.indexOfFirst { it.contains("code", true) || it.contains("emp", true) }
        val nameIdx = headers.indexOfFirst { it.contains("name", true) && !it.contains("father", true) && !it.contains("company", true) }
        if (nameIdx < 0) return Triple(emptyList(), emptyList(), emptyList())

        val genderIdx = headers.indexOfFirst { it.contains("gender", true) || it.contains("sex", true) }
        val desigIdx = headers.indexOfFirst { it.contains("desig", true) }
        val deptIdx = headers.indexOfFirst { it.contains("dept", true) || it.contains("depart", true) }
        val catIdx = headers.indexOfFirst { it.contains("cat", true) || it.contains("skill", true) }
        val rateIdx = headers.indexOfFirst { it.contains("rate", true) }

        val result = mutableListOf<Employee>()
        val dups = mutableListOf<String>()
        val errs = mutableListOf<String>()
        val seen = existingCodes.toMutableSet()

        rows.forEachIndexed { idx, row ->
            val name = row.getOrNull(nameIdx)?.value?.trim().orEmpty()
            if (name.length < 2 || name.equals("TOTAL", true)) return@forEachIndexed
            val code = row.getOrNull(codeIdx)?.value?.trim().orEmpty().ifBlank { "IMP-${100 + idx}" }
            if (code in seen) {
                dups.add("Duplicate code skipped: $code ($name)")
                return@forEachIndexed
            }
            seen.add(code)
            val rateStr = row.getOrNull(rateIdx)?.value?.replace(Regex("[^0-9.]"), "").orEmpty()
            val rate = rateStr.toDoubleOrNull() ?: 550.0
            if (rate < 0) {
                errs.add("Row ${idx + 2}: negative daily rate for $code")
                return@forEachIndexed
            }
            result.add(
                Employee(
                    serialNo = idx + 1,
                    employeeCode = code.take(40),
                    name = name.take(120),
                    gender = when (row.getOrNull(genderIdx)?.value?.trim()?.lowercase()) {
                        "f", "female" -> "Female"
                        "other" -> "Other"
                        else -> "Male"
                    },
                    designation = row.getOrNull(desigIdx)?.value?.trim().orEmpty().ifBlank { "Workman" },
                    department = row.getOrNull(deptIdx)?.value?.trim().orEmpty().ifBlank { "Operations" },
                    skillCategory = row.getOrNull(catIdx)?.value?.trim().orEmpty().ifBlank { "Skilled-1" },
                    dailyRate = rate,
                    active = true
                )
            )
        }
        return Triple(result, dups, errs)
    }

    private fun extractHolidaysFromRows(rows: List<List<ImportedCell>>): List<HolidayEntry> {
        return rows.mapNotNull { row ->
            val dateVal = row.getOrNull(0)?.value?.trim().orEmpty()
            val nameVal = row.getOrNull(2)?.value?.trim()?.ifBlank { row.getOrNull(1)?.value?.trim().orEmpty() }.orEmpty()
            if (dateVal.length >= 8 && nameVal.isNotBlank()) {
                HolidayEntry(
                    dateIso = dateVal.take(10),
                    dayName = row.getOrNull(1)?.value?.trim().orEmpty(),
                    holidayName = nameVal.take(140),
                    basis = row.getOrNull(3)?.value?.trim().orEmpty().ifBlank { "Imported Holiday" },
                    countAsNhFh = !row.getOrNull(4)?.value.equals("N", ignoreCase = true)
                )
            } else null
        }
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        sb.clear()
                    }
                }
                XmlPullParser.TEXT -> if (inSi) sb.append(parser.text)
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        list.add(sb.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorkbookSheetNames(xmlBytes: ByteArray): List<String> {
        val names = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "sheet") {
                val n = parser.getAttributeValue(null, "name")
                if (!n.isNullOrBlank()) names.add(n)
            }
            event = parser.next()
        }
        return names
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<ImportedCell>> {
        val rows = mutableListOf<List<ImportedCell>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var currentRow = mutableListOf<ImportedCell>()
        var cellRef = ""
        var cellType = ""
        var cellVal = ""
        var cellFormula: String? = null
        var activeTag = ""
        var event = parser.eventType

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    activeTag = parser.name
                    when (activeTag) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            cellRef = parser.getAttributeValue(null, "r") ?: ""
                            cellType = parser.getAttributeValue(null, "t") ?: ""
                            cellVal = ""
                            cellFormula = null
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text.orEmpty()
                    when (activeTag) {
                        "v", "t" -> cellVal += txt
                        "f" -> cellFormula = (cellFormula ?: "") + txt
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "c" -> {
                            val resolved = if (cellType == "s") {
                                cellVal.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: cellVal
                            } else cellVal
                            currentRow.add(ImportedCell(cellRef, resolved.trim(), cellFormula))
                        }
                        "row" -> if (currentRow.isNotEmpty()) rows.add(currentRow)
                    }
                    activeTag = ""
                }
            }
            event = parser.next()
        }
        return rows
    }

    /**
     * Exports a real multi-sheet OOXML (.xlsx) workbook preserving familiar worksheet names and column order.
     */
    fun exportFullWorkbookXlsx(
        output: OutputStream,
        company: Company,
        periodLabel: String,
        daysInMonth: Int,
        nhFhCount: Int,
        employees: List<Employee>,
        musters: List<MusterSummary>,
        wages: List<WageRowCalculation>,
        holidays: List<HolidayEntry>,
        rates: RateRevision,
        overtime: List<OvertimeEntry>,
        leaveSettings: LeaveSettings,
        leaveLedgers: List<LeaveLedgerEntry>,
        statutoryRecords: List<StatutoryRecord>,
        form24: Form24HalfYearSummary
    ) {
        val sheets = linkedMapOf<String, List<List<String>>>()

        sheets["Control"] = listOf(
            listOf("Field", "Value"),
            listOf("Company", company.name),
            listOf("Company Code", company.companyCode),
            listOf("Selected Payroll Month", periodLabel),
            listOf("Days in Month", "$daysInMonth"),
            listOf("NH/FH Holiday Count", "$nhFhCount"),
            listOf("Principal Employer", company.principalEmployer),
            listOf("PO Number", company.poNumber)
        )

        sheets["Muster Roll"] = buildList {
            add(listOf("S.No", "Employee Code", "Name", "Father/Husband", "Gender") + (1..daysInMonth).map { "$it" } + listOf("Worked", "W/O", "NH/FH", "Leave", "Absent", "Total", "OT Hrs", ">6P Warn", "Remarks"))
            musters.forEachIndexed { idx, m ->
                add(
                    listOf("${idx + 1}", m.employee.employeeCode, m.employee.name, m.employee.fatherHusbandName, m.employee.gender) +
                        (0 until daysInMonth).map { m.dailyCodes.getOrElse(it) { "" } } +
                        listOf("${m.totalWorkedDays}", "${m.weeklyOffDays}", "${m.nhFhEhDays}", "${m.leaveDays}", "${m.absentDays}", "${m.totalDays}", "${m.otHours}", if (m.continuousWorkWarning) "WARN" else "OK", m.remarks)
                )
            }
        }

        sheets["Wage Register"] = buildList {
            add(listOf("S.No", "Employee Code", "Name", "Gender", "Designation", "Department", "Category", "Daily Rate", "Days Worked", "NH/FH Days", "OT Hours", "Basic", "Basic Arrear", "VDA", "HRA", "Special Allowance", "NH/FH Wage", "Other Allowance", "Last Month Arrears", "OT Amount", "Gross", "PF", "ESI", "PTax", "LWF", "Other Deduction", "Total Deduction", "Net Payment"))
            wages.forEach { w ->
                add(listOf("${w.serialNo}", w.employee.employeeCode, w.employee.name, w.employee.gender, w.employee.designation, w.employee.department, w.employee.skillCategory, "${w.dailyRate}", "${w.totalDaysWorked}", "${w.nhFhDaysWorked}", "${w.otHours}", "${w.basic}", "${w.basicArrear}", "${w.vda}", "${w.hra}", "${w.specialAllowance}", "${w.nhFhWage}", "${w.otherAllowance}", "${w.lastMonthArrears}", "${w.otAmount}", "${w.gross}", "${w.pf}", "${w.esi}", "${w.ptax}", "${w.lwf}", "${w.otherDeduction}", "${w.totalDeduction}", "${w.netPayment}"))
            }
        }

        sheets["Holiday List"] = buildList {
            add(listOf("Date", "Day", "Holiday Name", "Basis", "Count NH/FH", "Notes"))
            holidays.forEach { h ->
                add(listOf(h.dateIso, h.dayName, h.holidayName, h.basis, if (h.countAsNhFh) "Y" else "N", h.notes))
            }
        }

        sheets["Rates"] = listOf(
            listOf("Parameter", "Value", "Revision"),
            listOf("PF Rate %", "${rates.pfRatePercent}", rates.revisionLabel),
            listOf("PF Wage Ceiling", "${rates.pfWageCeiling}", rates.effectiveDate),
            listOf("ESI Rate %", "${rates.esiRatePercent}", rates.revisionLabel),
            listOf("ESI Wage Ceiling", "${rates.esiWageCeiling}", rates.effectiveDate),
            listOf("OT Multiple", "${rates.otMultiple}", rates.revisionLabel),
            listOf("Hours / Day", "${rates.hoursPerDay}", rates.revisionLabel),
            listOf("NH/FH Extra Multiple", "${rates.nhFhMultiple}", rates.revisionLabel),
            listOf("Monthly Equivalent Days", "${rates.monthlyDays}", rates.revisionLabel)
        )

        sheets["Skilled Rates"] = buildList {
            add(listOf("Category", "Grade", "Earlier Rate", "Revised Rate", "Active Daily Rate", "Monthly Equivalent (${rates.monthlyDays}d)", "Revision"))
            rates.parsedSkilledRates().forEach { sr ->
                add(listOf(sr.category, sr.grade, "${sr.earlierRate}", "${sr.revisedRate}", "${sr.activeRate}", "${PayrollCalculationEngine.round2(sr.activeRate * rates.monthlyDays)}", sr.revisionName))
            }
        }

        sheets["Overtime Register"] = buildList {
            add(listOf("Employee ID", "Date", "Occasion", "Duration Hrs", "Payment Date", "Remarks"))
            overtime.forEach { ot ->
                add(listOf(ot.employeeId, ot.dateIso, ot.occasion, "${ot.durationHours}", ot.paymentDate, ot.remarks))
            }
        }

        sheets["Leave Settings"] = listOf(
            listOf("Setting", "Value"),
            listOf("Leave Earned / Full Month", "${leaveSettings.earnedPerFullMonth}"),
            listOf("Days Worked Threshold", "${leaveSettings.daysWorkedThreshold}"),
            listOf("Instructions", leaveSettings.instructions)
        )

        sheets["Form No 15 Leave"] = buildList {
            add(listOf("Employee ID", "Year", "Month", "Opening", "Days Worked", "Earned", "Enjoyed", "Closing", "Status"))
            leaveLedgers.forEach { l ->
                val earned = PayrollCalculationEngine.calculateLeaveEarned(l.daysWorked, leaveSettings)
                val closing = (l.openingBalance + earned - l.leaveEnjoyed).coerceAtLeast(0.0)
                add(listOf(l.employeeId, "${l.year}", "${l.month}", "${l.openingBalance}", "${l.daysWorked}", "$earned", "${l.leaveEnjoyed}", "$closing", l.status))
            }
        }

        sheets["Statutory Registers"] = buildList {
            add(listOf("Register Type", "Period", "Date", "Title", "Amount", "Details"))
            statutoryRecords.forEach { s ->
                add(listOf(s.registerType, s.periodId, s.entryDate, s.title, "${s.amount}", s.fields.toString()))
            }
        }

        sheets["Form XXIV Calc"] = buildList {
            add(listOf("Year", "Month", "Status", "Est Days", "Max Workmen", "OT Hours", "Mandays", "Gross Wages", "PF", "ESI"))
            form24.rows.forEach { r ->
                add(listOf("${r.year}", "${r.month}", r.status.name, "${r.estimatedDaysWorked}", "${r.maxWorkmenDay}", "${r.otHours}", "${r.mandays}", "${r.grossWages}", "${r.pfDeducted}", "${r.esiDeducted}"))
            }
        }

        writeMultiSheetXlsx(output, sheets)
    }

    private fun writeMultiSheetXlsx(output: OutputStream, sheets: Map<String, List<List<String>>>) {
        val entries = sheets.entries.toList()
        ZipOutputStream(output).use { zos ->
            // [Content_Types].xml
            val sheetOverrides = entries.indices.joinToString("") { i ->
                """<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            addZipText(
                zos, "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  $sheetOverrides
</Types>"""
            )

            // _rels/.rels
            addZipText(
                zos, "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            // xl/_rels/workbook.xml.rels
            val rels = entries.indices.joinToString("") { i ->
                """<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>"""
            }
            addZipText(
                zos, "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$rels</Relationships>"""
            )

            // xl/workbook.xml
            val sheetXmlDefs = entries.mapIndexed { i, e ->
                val safeName = xmlEscape(e.key.take(31))
                """<sheet name="$safeName" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
            }.joinToString("")
            addZipText(
                zos, "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>$sheetXmlDefs</sheets>
</workbook>"""
            )

            // xl/worksheets/sheetN.xml
            entries.forEachIndexed { idx, (_, rows) ->
                val sb = StringBuilder()
                sb.append("""<?xml version="1.0" encoding="UTF-8"?>""")
                sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                rows.forEachIndexed { rIdx, row ->
                    sb.append("""<row r="${rIdx + 1}">""")
                    row.forEachIndexed { cIdx, cellVal ->
                        val ref = "${colLetter(cIdx)}${rIdx + 1}"
                        val num = cellVal.toDoubleOrNull()
                        if (num != null && !cellVal.startsWith("0") || cellVal == "0") {
                            sb.append("""<c r="$ref"><v>$cellVal</v></c>""")
                        } else {
                            sb.append("""<c r="$ref" t="inlineStr"><is><t>${xmlEscape(cellVal)}</t></is></c>""")
                        }
                    }
                    sb.append("</row>")
                }
                sb.append("</sheetData></worksheet>")
                addZipText(zos, "xl/worksheets/sheet${idx + 1}.xml", sb.toString())
            }
        }
    }

    private fun addZipText(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun colLetter(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.insert(0, ('A' + (i % 26)))
            i = (i / 26) - 1
        }
        return sb.toString()
    }
}
