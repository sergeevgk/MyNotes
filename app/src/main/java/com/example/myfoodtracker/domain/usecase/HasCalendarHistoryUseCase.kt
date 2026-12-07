package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.PeriodRepository

class HasCalendarHistoryUseCase(
    private val periodRepository: PeriodRepository,
    private val dailyEntryRepository: DailyEntryRepository
) {
    operator fun invoke(): Boolean =
        periodRepository.hasAnyLogs() || dailyEntryRepository.hasAnyEntries()
}
