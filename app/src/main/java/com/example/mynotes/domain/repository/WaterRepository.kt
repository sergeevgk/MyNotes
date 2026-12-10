package com.example.mynotes.domain.repository

import com.example.mynotes.domain.model.WaterLog

interface WaterRepository {
    fun getWaterTotalMl(date: String): Int
    fun logWater(amountMl: Int, date: String): Int
    fun getAllWaterLogs(): List<WaterLog>
    fun getWaterLogsByDateRange(fromDate: String, toDate: String): List<WaterLog>
}
