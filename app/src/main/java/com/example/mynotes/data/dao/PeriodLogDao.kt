package com.example.mynotes.data.dao

import androidx.room3.Dao
import androidx.room3.Query
import com.example.mynotes.data.entity.PeriodLogEntity

@Dao
interface PeriodLogDao {

    @Query("SELECT * FROM period_logs WHERE date = :date")
    fun getByDate(date: String): PeriodLogEntity?

    @Query("SELECT * FROM period_logs ORDER BY date ASC")
    fun getAll(): List<PeriodLogEntity>

    @Query("SELECT * FROM period_logs WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC")
    fun getByDateRange(startDate: String, endDate: String): List<PeriodLogEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM period_logs)")
    fun hasAnyLogs(): Boolean
}
