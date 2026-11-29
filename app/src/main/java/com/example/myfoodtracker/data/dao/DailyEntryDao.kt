package com.example.myfoodtracker.data.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import com.example.myfoodtracker.data.entity.DailyEntryEntity

@Dao
interface DailyEntryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(entry: DailyEntryEntity)

    @Query("SELECT * FROM daily_entries WHERE date = :date")
    fun getByDate(date: String): DailyEntryEntity?

    @Query("SELECT * FROM daily_entries WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC")
    fun getByDateRange(startDate: String, endDate: String): List<DailyEntryEntity>

    @Query("DELETE FROM daily_entries WHERE date = :date")
    fun deleteByDate(date: String)
}
