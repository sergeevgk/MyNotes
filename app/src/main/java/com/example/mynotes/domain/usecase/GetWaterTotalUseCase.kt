package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.repository.WaterRepository

class GetWaterTotalUseCase(private val repository: WaterRepository) {
    operator fun invoke(date: String): Int = repository.getWaterTotalMl(date)
}
