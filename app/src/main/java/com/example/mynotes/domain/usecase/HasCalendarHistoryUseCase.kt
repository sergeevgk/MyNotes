package com.example.mynotes.domain.usecase

import com.example.mynotes.domain.repository.DailyEntryRepository
import com.example.mynotes.domain.repository.PeriodRepository

class HasCalendarHistoryUseCase(
    private val periodRepository: PeriodRepository,
    private val dailyEntryRepository: DailyEntryRepository
) {
    operator fun invoke(): Boolean =
        periodRepository.hasAnyLogs() || dailyEntryRepository.hasAnyEntries()
}
