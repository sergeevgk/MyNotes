package com.example.myfoodtracker.domain.repository

import com.example.myfoodtracker.domain.model.HistoricalImportParseResult

/**
 * Parses the raw UTF-8 content of a user-picked CSV or JSON history file into
 * validated domain rows. Implementations live in the data layer; the domain
 * and presentation layers only see this interface (AD-1).
 */
interface HistoricalDataParser {
    fun parse(rawContent: String, fileName: String? = null): HistoricalImportParseResult
}
