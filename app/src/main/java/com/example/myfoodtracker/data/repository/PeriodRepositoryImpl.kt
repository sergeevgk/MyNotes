package com.example.myfoodtracker.data.repository

import com.example.myfoodtracker.data.dao.PeriodLogDao
import com.example.myfoodtracker.data.entity.PeriodLogEntity
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.model.PeriodLog
import com.example.myfoodtracker.domain.repository.PeriodRepository
import java.time.LocalDate

class PeriodRepositoryImpl(
    private val periodLogDao: PeriodLogDao
) : PeriodRepository {

    override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate): List<PeriodLog> =
        periodLogDao.getByDateRange(startDate.toString(), endDate.toString()).map { it.toDomain() }

    override fun getAllLogs(): List<PeriodLog> =
        periodLogDao.getAll().map { it.toDomain() }

    override fun getLogByDate(date: LocalDate): PeriodLog? =
        periodLogDao.getByDate(date.toString())?.toDomain()

    override fun upsertLog(log: PeriodLog): Long =
        periodLogDao.upsert(log.toEntity())

    override fun deleteLogByDate(date: LocalDate) {
        periodLogDao.deleteByDate(date.toString())
    }

    private fun PeriodLogEntity.toDomain(): PeriodLog = PeriodLog(
        id = id,
        date = LocalDate.parse(date),
        flowIntensity = FlowIntensity.entries.firstOrNull {
            it.name.equals(flowIntensity, ignoreCase = true)
        } ?: FlowIntensity.MEDIUM,
        isConfirmed = isConfirmed
    )

    private fun PeriodLog.toEntity(): PeriodLogEntity = PeriodLogEntity(
        id = id,
        date = date.toString(),
        flowIntensity = flowIntensity.name,
        isConfirmed = isConfirmed
    )
}
