package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.repository.WaterRepository

class LogWaterUseCase(private val repository: WaterRepository) {
    operator fun invoke(amountMl: Int = 250, date: String): Int = repository.logWater(amountMl, date)
}
