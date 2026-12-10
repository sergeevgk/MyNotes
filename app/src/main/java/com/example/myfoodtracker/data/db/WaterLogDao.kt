package com.example.myfoodtracker.data.db

import androidx.room3.*

@Dao
interface WaterLogDao {
    @Query("SELECT * FROM water_logs WHERE profile_id = :profileId")
    fun getWaterLogsByProfileId(profileId: String): List<WaterLogEntity>

    @Query("SELECT * FROM water_logs WHERE profile_id = :profileId AND logged_date BETWEEN :fromDate AND :toDate")
    fun getWaterLogsByProfileIdAndDateRange(
        profileId: String,
        fromDate: String,
        toDate: String
    ): List<WaterLogEntity>

    @Query("SELECT COALESCE(SUM(amount_ml), 0) FROM water_logs WHERE profile_id = :profileId AND logged_date = :date")
    fun getTotalWaterMlByProfileIdAndDate(profileId: String, date: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertWaterLog(waterLog: WaterLogEntity)
}
