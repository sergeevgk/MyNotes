package com.example.myfoodtracker.domain.repository

import com.example.myfoodtracker.domain.model.PeriodLog
import java.time.LocalDate

interface PeriodRepository {
    fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog>
    fun getAllLogs(): List<PeriodLog>
    fun getLogByDate(date: LocalDate): PeriodLog?
    fun upsertLog(log: PeriodLog): Long
    fun deleteLogByDate(date: LocalDate)
    fun hasAnyLogs(): Boolean
}
