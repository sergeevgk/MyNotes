package com.example.myfoodtracker.domain.usecase

import com.example.myfoodtracker.domain.model.DailyRecord
import com.example.myfoodtracker.domain.repository.DailyEntryRepository
import com.example.myfoodtracker.domain.repository.PeriodRepository
import java.time.LocalDate

class GetDailyRecordUseCase(
    private val periodRepository: PeriodRepository,
    private val dailyEntryRepository: DailyEntryRepository
) {
    operator fun invoke(date: LocalDate): DailyRecord = DailyRecord(
        date = date,
        dailyEntry = dailyEntryRepository.getEntryByDate(date),
        periodLog = periodRepository.getLogByDate(date)
    )
}
