package com.example.myfoodtracker.data.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import com.example.myfoodtracker.data.entity.PeriodLogEntity

@Dao
interface PeriodLogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(log: PeriodLogEntity): Long

    @Query("SELECT * FROM period_logs WHERE date = :date")
    fun getByDate(date: String): PeriodLogEntity?

    @Query("SELECT * FROM period_logs ORDER BY date ASC")
    fun getAll(): List<PeriodLogEntity>

    @Query("SELECT * FROM period_logs WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC")
    fun getByDateRange(startDate: String, endDate: String): List<PeriodLogEntity>

    @Query("DELETE FROM period_logs WHERE date = :date")
    fun deleteByDate(date: String)

    @Query("SELECT EXISTS(SELECT 1 FROM period_logs)")
    fun hasAnyLogs(): Boolean

    @Query("UPDATE period_logs SET flowIntensity = :flowIntensity, isConfirmed = :isConfirmed WHERE date = :date")
    fun updateByDate(date: String, flowIntensity: String, isConfirmed: Boolean): Int
}
