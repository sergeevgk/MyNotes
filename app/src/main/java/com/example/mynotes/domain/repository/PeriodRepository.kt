package com.example.mynotes.domain.repository

import com.example.mynotes.domain.model.PeriodLog
import java.time.LocalDate

interface PeriodRepository {
    fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog>
    fun getAllLogs(): List<PeriodLog>
    fun getLogByDate(date: LocalDate): PeriodLog?
    fun hasAnyLogs(): Boolean
}
