package com.example.myfoodtracker.data.export

import com.example.myfoodtracker.domain.model.DailyEntry
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.HistoricalImportError
import com.example.myfoodtracker.domain.model.HistoricalImportParseResult
import com.example.myfoodtracker.domain.model.ParsedHistoricalImport
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.HistoricalDataParser
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * RFC 4180 CSV / JSON array parser for the historical import (story 5.1, AC #2/#3).
 *
 * Validates 100% of the rows before returning, and reports the exact 1-based
 * line number of the first offending row. Pure JVM logic — the caller performs
 * the file I/O off the main thread (AD-2).
 */
class HistoricalImportParser : HistoricalDataParser {

    override fun parse(rawContent: String, fileName: String?): HistoricalImportParseResult {
        // Strip a leading UTF-8 BOM before anything else; Excel-exported CSVs carry one.
        val content = rawContent.removePrefix(BOM)
        if (content.isBlank()) {
            return fail(HistoricalImportError.EmptyFile)
        }

        val isJson = content.trimStart().startsWith("[") ||
            content.trimStart().startsWith("{") ||
            fileName?.lowercase(Locale.ROOT)?.endsWith(".json") == true

        val result = if (isJson) parseJson(content) else parseCsv(content)

        // 0 valid records (e.g. only a header row, `[]`, or period.active=false
        // objects with no notes/chips) is an empty import, not a success.
        if (result is HistoricalImportParseResult.Success) {
            val parsed = result.parsed
            if (parsed.dailyEntries.isEmpty() && parsed.periodLogs.isEmpty()) {
                return fail(HistoricalImportError.EmptyFile)
            }
        }
        return result
    }

    // --- CSV (RFC 4180) ----------------------------------------------------------------

    private class CsvRecord(val fields: List<String>, val startLine: Int)

    /**
     * Character-level state machine: handles quoted fields, `""` escapes,
     * commas/newlines inside quotes, `\r\n` / `\n` / `\r` endings, and keeps
     * the exact 1-based starting line of every logical record. Never splits on
     * naive `split(",")` / `split("\n")` — multi-line quoted journal notes and
     * line-number accuracy both depend on this.
     */
    private fun parseCsv(content: String): HistoricalImportParseResult {
        val records = mutableListOf<CsvRecord>()
        val currentRecord = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var fieldStarted = false
        var quoteClosed = false
        var line = 1
        var recordStartLine = 1

        fun endField() {
            currentRecord.add(currentField.toString())
            currentField.setLength(0)
            fieldStarted = false
            quoteClosed = false
        }

        fun endRecord() {
            endField()
            if (currentRecord.any { it.isNotBlank() }) {
                records.add(CsvRecord(currentRecord.toList(), recordStartLine))
            }
            currentRecord.clear()
            recordStartLine = line
        }

        var index = 0
        while (index < content.length) {
            val c = content[index]
            if (inQuotes) {
                when {
                    c == '"' && index + 1 < content.length && content[index + 1] == '"' -> {
                        currentField.append('"')
                        index += 2
                    }
                    c == '"' -> {
                        inQuotes = false
                        quoteClosed = true
                        index++
                    }
                    else -> {
                        if (c == '\n' || (c == '\r' && (index + 1 >= content.length || content[index + 1] != '\n'))) {
                            line++
                        }
                        currentField.append(c)
                        index++
                    }
                }
                continue
            }
            when (c) {
                '"' -> {
                    if (fieldStarted || quoteClosed) {
                        return fail(HistoricalImportError.MalformedFile(recordStartLine))
                    }
                    inQuotes = true
                    fieldStarted = true
                    index++
                }
                ',' -> {
                    endField()
                    index++
                }
                '\r' -> {
                    line++
                    index += if (index + 1 < content.length && content[index + 1] == '\n') 2 else 1
                    endRecord()
                }
                '\n' -> {
                    line++
                    index++
                    endRecord()
                }
                else -> {
                    if (quoteClosed) {
                        return fail(HistoricalImportError.MalformedFile(recordStartLine))
                    }
                    fieldStarted = true
                    currentField.append(c)
                    index++
                }
            }
        }
        if (inQuotes) {
            return fail(HistoricalImportError.MalformedFile(recordStartLine))
        }
        if (currentField.isNotEmpty() || currentRecord.isNotEmpty() || quoteClosed) {
            endRecord()
        }
        if (records.isEmpty()) {
            return fail(HistoricalImportError.EmptyFile)
        }

        val header = records.first()
        val columnIndex = HashMap<String, Int>()
        for ((position, raw) in header.fields.withIndex()) {
            val normalized = normalizeHeaderName(raw)
            if (normalized.isNotEmpty() && columnIndex.containsKey(normalized)) {
                return fail(HistoricalImportError.InvalidHeader(header.startLine))
            }
            columnIndex[normalized] = position
        }
        val dateIndex = columnIndex[HEADER_DATE]
        val recordTypeIndex = columnIndex[HEADER_RECORD_TYPE]
        if (dateIndex == null || recordTypeIndex == null) {
            return fail(HistoricalImportError.InvalidHeader(header.startLine))
        }
        val flowIndex = columnIndex[HEADER_FLOW]
        val symptomsIndex = columnIndex[HEADER_SYMPTOMS]
        val noteIndex = columnIndex[HEADER_NOTE]
        val moodIndex = columnIndex[HEADER_MOOD]
        val energyIndex = columnIndex[HEADER_ENERGY]
        val sleepIndex = columnIndex[HEADER_SLEEP]

        val rows = mutableListOf<RawRow>()
        for (record in records.drop(1)) {
            fun field(index: Int?): String? =
                index?.let { record.fields.getOrNull(it) }?.trim()?.takeIf { it.isNotEmpty() }

            val dateRaw = field(dateIndex)
            val date = dateRaw?.let { parseStrictDate(it) }
                ?: return fail(HistoricalImportError.InvalidDateFormat(record.startLine))

            val recordTypeRaw = field(recordTypeIndex)
                ?: return fail(HistoricalImportError.InvalidRecordType(record.startLine, ""))
            val recordType = parseRecordType(recordTypeRaw)
                ?: return fail(HistoricalImportError.InvalidRecordType(record.startLine, recordTypeRaw))

            val flowRaw = field(flowIndex)
            var flow: FlowIntensity? = null
            if (flowRaw != null) {
                flow = parseFlowIntensity(flowRaw)
                    ?: return fail(HistoricalImportError.InvalidFlowIntensity(record.startLine, flowRaw))
            }

            rows.add(
                RawRow(
                    date = date,
                    recordType = recordType,
                    flow = flow,
                    symptoms = splitSymptoms(field(symptomsIndex)),
                    note = field(noteIndex),
                    mood = field(moodIndex)?.normalizeToken(),
                    energyLevel = field(energyIndex)?.normalizeToken(),
                    sleepQuality = field(sleepIndex)?.normalizeToken(),
                    line = record.startLine
                )
            )
        }
        return buildParsed(rows)
    }

    private fun normalizeHeaderName(raw: String): String = when (raw.trim().lowercase(Locale.ROOT)) {
        "intensity" -> HEADER_FLOW
        "energy" -> HEADER_ENERGY
        "sleep" -> HEADER_SLEEP
        else -> raw.trim().lowercase(Locale.ROOT)
    }

    // --- JSON --------------------------------------------------------------------------

    /**
     * Parses a top-level JSON array, supporting the nested `period` object shape
     * and the flat `record_type` + `flow_intensity` shape. A pre-scan records the
     * exact 1-based line of every top-level element so validation errors point at
     * the right line even inside a multi-line array.
     */
    private fun parseJson(content: String): HistoricalImportParseResult {
        val trimmed = content.trim()
        if (!trimmed.startsWith("[")) {
            return fail(HistoricalImportError.MalformedFile(1))
        }
        val elementLines = topLevelElementLines(content)
        val array = try {
            JSONArray(trimmed)
        } catch (_: JSONException) {
            return fail(HistoricalImportError.MalformedFile(1))
        }

        val rows = mutableListOf<RawRow>()
        for (i in 0 until array.length()) {
            val line = elementLines.getOrNull(i) ?: 1
            val element = array.opt(i)
            if (element !is JSONObject) {
                return fail(HistoricalImportError.MalformedFile(line))
            }
            when (val parsedElement = parseJsonElement(element, line)) {
                is JsonElementResult.Ok -> rows.add(parsedElement.row)
                is JsonElementResult.Err -> return fail(parsedElement.error)
            }
        }
        return buildParsed(rows)
    }

    private sealed class JsonElementResult {
        data class Ok(val row: RawRow) : JsonElementResult()
        data class Err(val error: HistoricalImportError) : JsonElementResult()
    }

    private fun JSONObject.optNonNullString(key: String): String? =
        if (isNull(key)) null else optString(key).trim().ifEmpty { null }

    private fun parseJsonElement(element: JSONObject, line: Int): JsonElementResult {
        val dateRaw = element.optNonNullString("date")
        val date = dateRaw?.let { parseStrictDate(it) }
            ?: return JsonElementResult.Err(HistoricalImportError.InvalidDateFormat(line))

        var recordType: RecordType? = null
        if (element.has("record_type") && !element.isNull("record_type")) {
            val raw = element.optString("record_type").trim()
            recordType = parseRecordType(raw)
                ?: return JsonElementResult.Err(HistoricalImportError.InvalidRecordType(line, raw))
        }

        var flow: FlowIntensity? = null
        val flatFlowRaw = element.optNonNullString("flow_intensity")
            ?: element.optNonNullString("intensity")
        if (flatFlowRaw != null) {
            flow = parseFlowIntensity(flatFlowRaw)
                ?: return JsonElementResult.Err(HistoricalImportError.InvalidFlowIntensity(line, flatFlowRaw))
        }

        var nestedActive = false
        if (element.has("period") && !element.isNull("period")) {
            val period = element.optJSONObject("period")
                ?: return JsonElementResult.Err(HistoricalImportError.MalformedFile(line))
            nestedActive = period.optBoolean("active", false)
            val nestedFlowRaw = period.optNonNullString("flow")
            if (nestedFlowRaw != null) {
                val nestedFlow = parseFlowIntensity(nestedFlowRaw)
                    ?: return JsonElementResult.Err(HistoricalImportError.InvalidFlowIntensity(line, nestedFlowRaw))
                flow = flow ?: nestedFlow
            }
        }

        val symptoms = when {
            element.has("symptoms") && !element.isNull("symptoms") && element.opt("symptoms") is JSONArray -> {
                val arr = element.getJSONArray("symptoms")
                (0 until arr.length())
                    .mapNotNull { idx -> if (arr.isNull(idx)) null else arr.optString(idx) }
                    .flatMap { splitSymptoms(it) }
            }
            element.has("symptoms") && !element.isNull("symptoms") ->
                splitSymptoms(element.optNonNullString("symptoms"))
            else -> emptyList()
        }

        return JsonElementResult.Ok(
            RawRow(
                date = date,
                recordType = recordType,
                flow = flow,
                isPeriodActive = nestedActive,
                symptoms = symptoms,
                note = element.optNonNullString("note"),
                mood = element.optNonNullString("mood")?.normalizeToken(),
                energyLevel = (element.optNonNullString("energy_level")
                    ?: element.optNonNullString("energyLevel"))?.normalizeToken(),
                sleepQuality = (element.optNonNullString("sleep_quality")
                    ?: element.optNonNullString("sleepQuality"))?.normalizeToken(),
                line = line
            )
        )
    }

    /**
     * Single-pass O(N) pre-scan recording the exact 1-based line number of
     * every top-level array element (objects, arrays, strings, and primitives)
     * across `\r\n`, `\n`, and `\r` line endings.
     */
    private fun topLevelElementLines(content: String): List<Int> {
        val arrayStart = content.indexOf('[')
        if (arrayStart < 0) return emptyList()
        var currentLine = 1
        for (i in 0 until arrayStart) {
            val ch = content[i]
            if (ch == '\n' || (ch == '\r' && (i + 1 >= content.length || content[i + 1] != '\n'))) {
                currentLine++
            }
        }
        val lines = mutableListOf<Int>()
        var depth = 1
        var inString = false
        var escaped = false
        var expectingValue = true
        for (i in arrayStart + 1 until content.length) {
            val c = content[i]
            if (c == '\n' || (c == '\r' && (i + 1 >= content.length || content[i + 1] != '\n'))) {
                currentLine++
            }
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            if (c.isWhitespace()) continue
            if (depth == 1 && expectingValue && c != ']') {
                lines.add(currentLine)
                expectingValue = false
            }
            when (c) {
                '"' -> inString = true
                '{', '[' -> depth++
                '}', ']' -> {
                    depth--
                    if (depth == 0) break
                }
                ',' -> if (depth == 1) expectingValue = true
            }
        }
        return lines
    }

    // --- Shared row model, validation and expansion ------------------------------------

    private enum class RecordType { PERIOD_START, PERIOD_ONGOING, PERIOD_END, NOTE }

    private class RawRow(
        val date: LocalDate,
        val recordType: RecordType?,
        val flow: FlowIntensity?,
        val isPeriodActive: Boolean = false,
        val symptoms: List<String> = emptyList(),
        val note: String? = null,
        val mood: String? = null,
        val energyLevel: String? = null,
        val sleepQuality: String? = null,
        val line: Int
    )

    /**
     * Consolidates validated rows per date, expands paired
     * `period_start` → `period_end` ranges (AD-12), and only materialises a
     * `DailyEntry` when at least one journal field is non-empty.
     */
    private fun buildParsed(rows: List<RawRow>): HistoricalImportParseResult {
        val sortedRows = rows.sortedWith(
            compareBy<RawRow>({ it.date }, { it.recordType.sortOrder() })
        )

        // Track explicit period flows separately from period date membership so
        // a blank-flow row on the same date cannot shadow an explicit flow on
        // another row for that date. Any period date without an explicit flow
        // defaults to MEDIUM (AC #2).
        val periodDates = LinkedHashSet<LocalDate>()
        val explicitFlow = LinkedHashMap<LocalDate, FlowIntensity>()

        // Range expansion: pair each period_start with the next period_end when
        // no newer period_start intervenes and the span is at most 30 days.
        var openStart: LocalDate? = null
        for (row in sortedRows) {
            if (row.recordType in PERIOD_TYPES || row.isPeriodActive) {
                periodDates.add(row.date)
                val flow = row.flow
                if (flow != null && !explicitFlow.containsKey(row.date)) {
                    explicitFlow[row.date] = flow
                }
            }
            when (row.recordType) {
                RecordType.PERIOD_START -> openStart = row.date
                RecordType.PERIOD_END -> {
                    val open = openStart
                    openStart = null
                    open?.let { start ->
                        val days = ChronoUnit.DAYS.between(start, row.date)
                        if (days in 0..MAX_EXPANSION_DAYS) {
                            var day: LocalDate = start
                            while (!day.isAfter(row.date)) {
                                periodDates.add(day)
                                day = day.plusDays(1)
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        // Period rows: every explicit period marker plus the expanded gap days.
        val periodLogs = periodDates
            .sorted()
            .map { date ->
                PeriodLog(
                    date = date,
                    flowIntensity = explicitFlow[date] ?: DEFAULT_FLOW,
                    isConfirmed = true
                )
            }

        // Per-date journal consolidation.
        class DayAccumulator {
            var mood: String? = null
            var energyLevel: String? = null
            var sleepQuality: String? = null
            val symptoms = LinkedHashSet<String>()
            val notes = mutableListOf<String>()
        }

        val accumulators = LinkedHashMap<LocalDate, DayAccumulator>()
        for (row in sortedRows) {
            val hasJournalData = row.mood != null || row.energyLevel != null ||
                row.sleepQuality != null || row.symptoms.isNotEmpty() || !row.note.isNullOrBlank()
            if (!hasJournalData) continue
            val acc = accumulators.getOrPut(row.date) { DayAccumulator() }
            if (acc.mood == null) acc.mood = row.mood
            if (acc.energyLevel == null) acc.energyLevel = row.energyLevel
            if (acc.sleepQuality == null) acc.sleepQuality = row.sleepQuality
            row.symptoms.forEach { acc.symptoms.add(it) }
            if (!row.note.isNullOrBlank() && acc.notes.none { it == row.note }) {
                acc.notes.add(row.note)
            }
        }

        val dailyEntries = accumulators.map { (date, acc) ->
            DailyEntry(
                date = date,
                mood = acc.mood,
                energyLevel = acc.energyLevel,
                sleepQuality = acc.sleepQuality,
                symptoms = acc.symptoms.toList(),
                freeformNote = acc.notes.joinToString("\n").ifEmpty { null }
            )
        }

        return HistoricalImportParseResult.Success(
            ParsedHistoricalImport(dailyEntries = dailyEntries, periodLogs = periodLogs)
        )
    }

    private fun RecordType?.sortOrder(): Int = when (this) {
        RecordType.PERIOD_START -> 0
        RecordType.PERIOD_ONGOING -> 1
        RecordType.PERIOD_END -> 2
        RecordType.NOTE -> 3
        null -> 4
    }

    private fun fail(error: HistoricalImportError): HistoricalImportParseResult =
        HistoricalImportParseResult.Failure(error)

    private fun parseStrictDate(raw: String): LocalDate? {
        if (!ISO_DATE_REGEX.matches(raw)) return null
        return try {
            LocalDate.parse(raw)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun parseRecordType(raw: String): RecordType? = when (raw.trim().lowercase(Locale.ROOT)) {
        "period_start" -> RecordType.PERIOD_START
        "period_ongoing" -> RecordType.PERIOD_ONGOING
        "period_end" -> RecordType.PERIOD_END
        "note" -> RecordType.NOTE
        else -> null
    }

    private fun parseFlowIntensity(raw: String): FlowIntensity? = try {
        FlowIntensity.valueOf(raw.trim().uppercase(Locale.ROOT))
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun splitSymptoms(raw: String?): List<String> =
        raw.orEmpty()
            .split(';')
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()

    private fun String.normalizeToken(): String = trim().lowercase(Locale.ROOT)

    private companion object {
        const val BOM = "\uFEFF"
        const val MAX_EXPANSION_DAYS = 30L
        val DEFAULT_FLOW = FlowIntensity.MEDIUM
        val ISO_DATE_REGEX = Regex("\\d{4}-\\d{2}-\\d{2}")
        val PERIOD_TYPES = setOf(
            RecordType.PERIOD_START,
            RecordType.PERIOD_ONGOING,
            RecordType.PERIOD_END
        )
        const val HEADER_DATE = "date"
        const val HEADER_RECORD_TYPE = "record_type"
        const val HEADER_FLOW = "flow_intensity"
        const val HEADER_SYMPTOMS = "symptoms"
        const val HEADER_NOTE = "note"
        const val HEADER_MOOD = "mood"
        const val HEADER_ENERGY = "energy_level"
        const val HEADER_SLEEP = "sleep_quality"
    }
}
