package com.example.myfoodtracker.data.export

import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.HistoricalImportError
import com.example.myfoodtracker.domain.model.HistoricalImportParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistoricalImportParserTest {

    private val parser = HistoricalImportParser()

    private fun parse(content: String, fileName: String? = null): HistoricalImportParseResult =
        parser.parse(content, fileName)

    private fun success(result: HistoricalImportParseResult) =
        (result as HistoricalImportParseResult.Success).parsed

    private fun failure(result: HistoricalImportParseResult): HistoricalImportError =
        (result as HistoricalImportParseResult.Failure).error

    // --- Valid RFC 4180 CSV ---------------------------------------------------------

    @Test
    fun csv_allRecordTypes_symptomsNotesAndFlows() {
        val csv = """
            date,record_type,flow_intensity,symptoms,note
            2023-01-15,period_start,MEDIUM,"cramps","Started during morning"
            2023-01-16,period_ongoing,HEAVY,"cramps;headache",
            2023-01-17,period_end,SPOTTING,,Felt better by evening
            2023-01-28,note,,,Went for a long walk feeling great
        """.trimIndent()

        val parsed = success(parse(csv))

        assertEquals(
            listOf(
                LocalDate.of(2023, 1, 15) to FlowIntensity.MEDIUM,
                LocalDate.of(2023, 1, 16) to FlowIntensity.HEAVY,
                LocalDate.of(2023, 1, 17) to FlowIntensity.SPOTTING
            ),
            parsed.periodLogs.map { it.date to it.flowIntensity }
        )
        assertTrue(parsed.periodLogs.all { it.isConfirmed })

        val byDate = parsed.dailyEntries.associateBy { it.date }
        assertEquals(listOf("cramps"), byDate[LocalDate.of(2023, 1, 15)]?.symptoms)
        assertEquals("Started during morning", byDate[LocalDate.of(2023, 1, 15)]?.freeformNote)
        assertEquals(listOf("cramps", "headache"), byDate[LocalDate.of(2023, 1, 16)]?.symptoms)
        // period_end with a note keeps the note but no period entry fields.
        assertEquals("Felt better by evening", byDate[LocalDate.of(2023, 1, 17)]?.freeformNote)
        assertEquals("Went for a long walk feeling great", byDate[LocalDate.of(2023, 1, 28)]?.freeformNote)
        assertEquals(4, parsed.dailyEntries.size)
    }

    @Test
    fun csv_quotedCommasEscapedQuotesAndMultiLineNote() {
        val csv = """
            date,record_type,note
            2023-02-01,note,"line one
            line two, with comma ""quoted"" text"
            2023-02-02,note,after multiline
        """.trimIndent()

        val parsed = success(parse(csv))

        val byDate = parsed.dailyEntries.associateBy { it.date }
        assertEquals(
            "line one\nline two, with comma \"quoted\" text",
            byDate[LocalDate.of(2023, 2, 1)]?.freeformNote
        )
        assertEquals(
            "after multiline",
            byDate[LocalDate.of(2023, 2, 2)]?.freeformNote
        )
    }

    @Test
    fun csv_stripsBomAndHandlesCrLf() {
        val csv = "\uFEFFdate,record_type,flow_intensity,note\r\n" +
            "2023-01-15,period_start,LIGHT,\r\n" +
            "2023-01-28,note,,walked\r\n"

        val parsed = success(parse(csv))

        assertEquals(LocalDate.of(2023, 1, 15), parsed.periodLogs.single().date)
        assertEquals(FlowIntensity.LIGHT, parsed.periodLogs.single().flowIntensity)
        assertEquals(1, parsed.dailyEntries.size)
    }

    @Test
    fun csv_intensityAliasAndOptionalColumns() {
        val csv = """
            date,record_type,intensity,mood,energy,sleep,symptoms
            2023-01-15,period_start,HEAVY,pleasant,high,well_rested,cramps
        """.trimIndent()

        val parsed = success(parse(csv, "history.csv"))

        assertEquals(FlowIntensity.HEAVY, parsed.periodLogs.single().flowIntensity)
        val entry = parsed.dailyEntries.single()
        assertEquals("pleasant", entry.mood)
        assertEquals("high", entry.energyLevel)
        assertEquals("well_rested", entry.sleepQuality)
        assertEquals(listOf("cramps"), entry.symptoms)
    }

    @Test
    fun csv_blankFlowOnPeriodRowDefaultsToMedium() {
        val csv = """
            date,record_type,flow_intensity
            2023-01-15,period_start,
        """.trimIndent()

        val parsed = success(parse(csv))

        assertEquals(FlowIntensity.MEDIUM, parsed.periodLogs.single().flowIntensity)
    }

    // --- Range expansion (AD-12) ----------------------------------------------------

    @Test
    fun csv_pairedStartEndExpandsGapDaysWithMedium() {
        val csv = """
            date,record_type,flow_intensity
            2023-01-15,period_start,HEAVY
            2023-01-19,period_end,SPOTTING
        """.trimIndent()

        val parsed = success(parse(csv))

        assertEquals(
            listOf(
                LocalDate.of(2023, 1, 15) to FlowIntensity.HEAVY,
                LocalDate.of(2023, 1, 16) to FlowIntensity.MEDIUM,
                LocalDate.of(2023, 1, 17) to FlowIntensity.MEDIUM,
                LocalDate.of(2023, 1, 18) to FlowIntensity.MEDIUM,
                LocalDate.of(2023, 1, 19) to FlowIntensity.SPOTTING
            ),
            parsed.periodLogs.map { it.date to it.flowIntensity }
        )
        assertTrue(parsed.dailyEntries.isEmpty())
    }

    @Test
    fun csv_explicitOngoingRowsKeepTheirFlow() {
        val csv = """
            date,record_type,flow_intensity
            2023-01-15,period_start,MEDIUM
            2023-01-16,period_ongoing,LIGHT
            2023-01-17,period_end,SPOTTING
        """.trimIndent()

        val parsed = success(parse(csv))

        assertEquals(3, parsed.periodLogs.size)
        assertEquals(FlowIntensity.LIGHT, parsed.periodLogs[1].flowIntensity)
    }

    @Test
    fun csv_interveningStartClosesPriorSpanWithoutBridging() {
        val csv = """
            date,record_type,flow_intensity
            2023-01-15,period_start,HEAVY
            2023-01-20,period_start,MEDIUM
            2023-01-22,period_end,SPOTTING
        """.trimIndent()

        val parsed = success(parse(csv))

        // The unmatched 01-15 start stays a single explicit day; the second
        // span expands 01-20..01-22. No bridging across cycles.
        assertEquals(
            listOf(
                LocalDate.of(2023, 1, 15) to FlowIntensity.HEAVY,
                LocalDate.of(2023, 1, 20) to FlowIntensity.MEDIUM,
                LocalDate.of(2023, 1, 21) to FlowIntensity.MEDIUM,
                LocalDate.of(2023, 1, 22) to FlowIntensity.SPOTTING
            ),
            parsed.periodLogs.map { it.date to it.flowIntensity }
        )
    }

    @Test
    fun csv_rangeLongerThan30DaysIsNotExpanded() {
        val csv = """
            date,record_type,flow_intensity
            2023-01-01,period_start,MEDIUM
            2023-02-15,period_end,SPOTTING
        """.trimIndent()

        val parsed = success(parse(csv))

        assertEquals(2, parsed.periodLogs.size)
    }

    // --- JSON -----------------------------------------------------------------------

    @Test
    fun json_nestedPeriodShape() {
        val json = """
            [
              {
                "date": "2023-01-15",
                "period": { "active": true, "flow": "MEDIUM" },
                "symptoms": ["cramps"],
                "note": "Started during morning"
              },
              {
                "date": "2023-01-28",
                "mood": "pleasant",
                "note": "Went for a long walk feeling great"
              }
            ]
        """.trimIndent()

        val parsed = success(parse(json, "history.json"))

        assertEquals(1, parsed.periodLogs.size)
        assertEquals(LocalDate.of(2023, 1, 15), parsed.periodLogs[0].date)
        assertEquals(FlowIntensity.MEDIUM, parsed.periodLogs[0].flowIntensity)

        val byDate = parsed.dailyEntries.associateBy { it.date }
        assertEquals(listOf("cramps"), byDate[LocalDate.of(2023, 1, 15)]?.symptoms)
        assertEquals("Started during morning", byDate[LocalDate.of(2023, 1, 15)]?.freeformNote)
        assertEquals("pleasant", byDate[LocalDate.of(2023, 1, 28)]?.mood)
        assertEquals("Went for a long walk feeling great", byDate[LocalDate.of(2023, 1, 28)]?.freeformNote)
    }

    @Test
    fun json_flatRecordTypeShapeWithDefaultFlow() {
        val json = """
            [
              {"date": "2023-01-15", "record_type": "period_start", "flow_intensity": "LIGHT"},
              {"date": "2023-01-16", "record_type": "period_end"},
              {"date": "2023-01-20", "mood": "neutral", "energy_level": "low"}
            ]
        """.trimIndent()

        val parsed = success(parse(json))

        assertEquals(
            listOf(
                LocalDate.of(2023, 1, 15) to FlowIntensity.LIGHT,
                LocalDate.of(2023, 1, 16) to FlowIntensity.MEDIUM
            ),
            parsed.periodLogs.map { it.date to it.flowIntensity }
        )
        val entry = parsed.dailyEntries.single()
        assertEquals(LocalDate.of(2023, 1, 20), entry.date)
        assertEquals("neutral", entry.mood)
        assertEquals("low", entry.energyLevel)
        assertNull(entry.freeformNote)
    }

    @Test
    fun json_activePeriodWithoutFlowDefaultsToMedium() {
        val json = """[{"date": "2023-01-15", "period": {"active": true}}]"""

        val parsed = success(parse(json))

        assertEquals(FlowIntensity.MEDIUM, parsed.periodLogs.single().flowIntensity)
    }

    @Test
    fun json_semicolonStringSymptoms() {
        val json = """[{"date": "2023-01-15", "symptoms": "Cramps;Headache"}]"""

        val parsed = success(parse(json))

        assertEquals(listOf("cramps", "headache"), parsed.dailyEntries.single().symptoms)
    }

    // --- Exact 1-based line-number errors --------------------------------------------

    @Test
    fun csv_invalidDateAfterMultiLineNoteReportsExactLine() {
        val csv = "date,record_type,note\n" +
            "2023-02-01,note,\"multi\n" +
            "line\"\n" +
            "2023-02-02,note,\n" +
            "2023-02-3x,note,bad\n"

        val result = parse(csv)

        assertEquals(HistoricalImportError.InvalidDateFormat(5), failure(result))
    }

    @Test
    fun csv_invalidRecordTypeReportsLineAndRawValue() {
        val csv = """
            date,record_type
            2023-01-15,period_middle
        """.trimIndent()

        val result = parse(csv)

        assertEquals(
            HistoricalImportError.InvalidRecordType(2, "period_middle"),
            failure(result)
        )
    }

    @Test
    fun csv_invalidFlowIntensityReportsLine() {
        val csv = """
            date,record_type,flow_intensity
            2023-01-15,period_start,GUSHING
        """.trimIndent()

        val result = parse(csv)

        assertEquals(
            HistoricalImportError.InvalidFlowIntensity(2, "GUSHING"),
            failure(result)
        )
    }

    @Test
    fun csv_missingRequiredColumnsReportsHeaderLine() {
        val csv = """
            date,symptoms,note
            2023-01-15,cramps,hello
        """.trimIndent()

        val result = parse(csv)

        assertEquals(HistoricalImportError.InvalidHeader(1), failure(result))
    }

    @Test
    fun csv_unterminatedQuoteIsMalformed() {
        val csv = "date,record_type,note\n" +
            "2023-01-15,note,\"unterminated\n"

        val result = parse(csv)

        assertEquals(HistoricalImportError.MalformedFile(2), failure(result))
    }

    @Test
    fun json_invalidDateInsideArrayReportsElementLine() {
        val json = """
            [
              {
                "date": "2023-01-15"
              },
              {
                "date": "2023-13-40"
              }
            ]
        """.trimIndent()

        val result = parse(json)

        assertEquals(HistoricalImportError.InvalidDateFormat(5), failure(result))
    }

    @Test
    fun json_handlesExplicitNullOptionalFieldsAndNullPeriod() {
        val json = """
            [
              {
                "date": "2023-01-15",
                "period": null,
                "record_type": null,
                "flow_intensity": null,
                "mood": null,
                "energy_level": null,
                "sleep_quality": null,
                "symptoms": [null, "cramps"],
                "note": null
              }
            ]
        """.trimIndent()

        val parsed = success(parse(json))

        assertTrue(parsed.periodLogs.isEmpty())
        val entry = parsed.dailyEntries.single()
        assertEquals(listOf("cramps"), entry.symptoms)
        assertEquals(null, entry.freeformNote)
        assertEquals(null, entry.mood)
        assertEquals(null, entry.energyLevel)
        assertEquals(null, entry.sleepQuality)
    }

    @Test
    fun json_primitiveElementReportsExactLineAndCrOnlyLinesAreCounted() {
        val json = "[\r{\"date\": \"2023-01-15\", \"note\": \"ok\"},\r123\r]"
        assertEquals(HistoricalImportError.MalformedFile(3), failure(parse(json)))
    }

    @Test
    fun csv_crOnlyInsideQuotedNoteTracksExactLineNumber() {
        val csv = "date,record_type,note\r" +
            "2023-01-15,note,\"line1\rline2\"\r" +
            "bad-date,note,oops\r"

        assertEquals(HistoricalImportError.InvalidDateFormat(4), failure(parse(csv)))
    }

    @Test
    fun csv_rejectsMidFieldQuoteTrailingCharsAfterQuoteAndDuplicateHeaders() {
        val midField = "date,record_type,note\n2023-01-15,note,5\"4 tall\n"
        assertEquals(HistoricalImportError.MalformedFile(2), failure(parse(midField)))

        val trailing = "date,record_type,note\n2023-01-15,note,\"hello\"world\n"
        assertEquals(HistoricalImportError.MalformedFile(2), failure(parse(trailing)))

        val dupHeader = "date,record_type,flow_intensity,intensity\n2023-01-15,period_start,HEAVY,LIGHT\n"
        assertEquals(HistoricalImportError.InvalidHeader(1), failure(parse(dupHeader)))
    }

    @Test
    fun sameDate_blankFlowDoesNotShadowExplicitFlowAndEndBeforeStartDoesNotBridge() {
        val csv = """
            date,record_type,flow_intensity
            2023-01-15,period_end,
            2023-01-15,period_start,HEAVY
            2023-01-25,period_end,LIGHT
        """.trimIndent()

        val parsed = success(parse(csv))

        val jan15 = parsed.periodLogs.first { it.date == LocalDate.of(2023, 1, 15) }
        assertEquals(FlowIntensity.HEAVY, jan15.flowIntensity)
        // Same-date start + end closes on 2023-01-15, so 2023-01-16..24 are NOT bridged to 2023-01-25.
        assertEquals(2, parsed.periodLogs.size)
    }

    @Test
    fun json_invalidRecordTypeAndFlowReportLine() {
        val result = parse("""[{"date": "2023-01-15", "record_type": "period_noon"}]""")
        assertEquals(
            HistoricalImportError.InvalidRecordType(1, "period_noon"),
            failure(result)
        )

        val flowResult = parse(
            """[{"date": "2023-01-15", "period": {"active": true, "flow": "TSUNAMI"}}]"""
        )
        assertEquals(
            HistoricalImportError.InvalidFlowIntensity(1, "TSUNAMI"),
            failure(flowResult)
        )
    }

    @Test
    fun json_malformedSyntaxAndNonArrayAreRejected() {
        assertEquals(
            HistoricalImportError.MalformedFile(1),
            failure(parse("{ not json"))
        )
        assertEquals(
            HistoricalImportError.MalformedFile(1),
            failure(parse("""{"date": "2023-01-15"}"""))
        )
        assertEquals(
            HistoricalImportError.MalformedFile(1),
            failure(parse("""[{"date": "2023-01-15",}"""))
        )
    }

    // --- Empty files ----------------------------------------------------------------

    @Test
    fun emptyAndHeaderOnlyInputsReturnEmptyFile() {
        assertEquals(HistoricalImportError.EmptyFile, failure(parse("")))
        assertEquals(HistoricalImportError.EmptyFile, failure(parse("   \n  ")))
        assertEquals(HistoricalImportError.EmptyFile, failure(parse("[]")))
        assertEquals(
            HistoricalImportError.EmptyFile,
            failure(parse("date,record_type\n"))
        )
    }

    @Test
    fun json_periodInactiveWithNoJournalDataIsEmptyFile() {
        val json = """[{"date": "2023-01-15", "period": {"active": false}}]"""

        assertEquals(HistoricalImportError.EmptyFile, failure(parse(json)))
    }

    // --- Consolidation ----------------------------------------------------------------

    @Test
    fun sameDateRowsConsolidateNotesSymptomsAndChips() {
        val csv = """
            date,record_type,symptoms,note,mood
            2023-01-15,note,cramps,first note,
            2023-01-15,note,CRAMPS;headache,second note,pleasant
        """.trimIndent()

        val parsed = success(parse(csv))

        assertEquals(1, parsed.dailyEntries.size)
        val entry = parsed.dailyEntries.single()
        assertEquals(LocalDate.of(2023, 1, 15), entry.date)
        assertEquals(listOf("cramps", "headache"), entry.symptoms)
        assertEquals("first note\nsecond note", entry.freeformNote)
        assertEquals("pleasant", entry.mood)
    }

    @Test
    fun periodOnlyRowsNeverCreateEmptyDailyEntries() {
        val csv = """
            date,record_type,flow_intensity
            2023-01-15,period_start,MEDIUM
            2023-01-16,period_end,SPOTTING
        """.trimIndent()

        val parsed = success(parse(csv))

        assertEquals(2, parsed.periodLogs.size)
        assertTrue(parsed.dailyEntries.isEmpty())
    }
}
