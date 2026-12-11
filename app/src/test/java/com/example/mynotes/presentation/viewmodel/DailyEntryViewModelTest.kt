package com.example.mynotes.presentation.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.mynotes.domain.model.DailyEntry
import com.example.mynotes.domain.model.DailyEntryOptions
import com.example.mynotes.domain.model.FlowIntensity
import com.example.mynotes.domain.model.PeriodLog
import com.example.mynotes.domain.repository.DailyEntryRepository
import com.example.mynotes.domain.repository.PeriodRepository
import com.example.mynotes.domain.usecase.GetDailyRecordUseCase
import com.example.mynotes.domain.usecase.SaveDailyRecordUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class DailyEntryViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private lateinit var periodRepository: FakePeriodRepository
    private lateinit var dailyEntryRepository: FakeDailyEntryRepository
    private lateinit var viewModel: DailyEntryViewModel

    private val targetDate = LocalDate.of(2026, 11, 3)

    @Before
    fun setUp() {
        periodRepository = FakePeriodRepository()
        dailyEntryRepository = FakeDailyEntryRepository()
        viewModel = DailyEntryViewModel(
            GetDailyRecordUseCase(periodRepository, dailyEntryRepository),
            SaveDailyRecordUseCase(dailyEntryRepository)
        )
    }

    @Test
    fun `loadDate populates empty state when no records exist`() {
        viewModel.loadDate(targetDate)

        val state = viewModel.uiState.value!!
        assertEquals(targetDate, state.date)
        assertFalse(state.isPeriodActive)
        assertEquals(FlowIntensity.MEDIUM, state.flowIntensity)
        assertNull(state.mood)
        assertNull(state.sleepQuality)
        assertNull(state.energyLevel)
        assertTrue(state.symptoms.isEmpty())
        assertEquals("", state.freeformNote)
        assertFalse(state.isDirty)
    }

    @Test
    fun `loadDate is idempotent across rotation for same date and preserves unsaved draft`() {
        viewModel.loadDate(targetDate)
        viewModel.setPeriodActive(true)
        viewModel.setFreeformNote("Draft note")

        viewModel.loadDate(targetDate)

        val state = viewModel.uiState.value!!
        assertTrue(state.isPeriodActive)
        assertEquals("Draft note", state.freeformNote)
        assertTrue(state.isDirty)
    }

    @Test
    fun `period toggle defaults flow to MEDIUM and setFlowIntensity activates period`() {
        viewModel.loadDate(targetDate)

        viewModel.setPeriodActive(true)
        assertEquals(FlowIntensity.MEDIUM, viewModel.uiState.value!!.flowIntensity)
        assertTrue(viewModel.uiState.value!!.isPeriodActive)

        viewModel.setFlowIntensity(FlowIntensity.HEAVY)
        assertEquals(FlowIntensity.HEAVY, viewModel.uiState.value!!.flowIntensity)
        assertTrue(viewModel.uiState.value!!.isPeriodActive)

        viewModel.setPeriodActive(false)
        assertFalse(viewModel.uiState.value!!.isPeriodActive)
    }

    @Test
    fun `mood is single-select and tapping active mood deselects it`() {
        viewModel.loadDate(targetDate)

        viewModel.toggleMood(DailyEntryOptions.MOOD_PLEASANT)
        assertEquals(DailyEntryOptions.MOOD_PLEASANT, viewModel.uiState.value!!.mood)

        viewModel.toggleMood(DailyEntryOptions.MOOD_UNPLEASANT)
        assertEquals(DailyEntryOptions.MOOD_UNPLEASANT, viewModel.uiState.value!!.mood)

        viewModel.toggleMood(DailyEntryOptions.MOOD_UNPLEASANT)
        assertNull(viewModel.uiState.value!!.mood)
    }

    @Test
    fun `sleepQuality and energyLevel are independent mutually exclusive pairs`() {
        viewModel.loadDate(targetDate)

        viewModel.toggleSleepQuality(DailyEntryOptions.SLEEP_WELL_RESTED)
        viewModel.toggleEnergyLevel(DailyEntryOptions.ENERGY_HIGH)

        assertEquals(DailyEntryOptions.SLEEP_WELL_RESTED, viewModel.uiState.value!!.sleepQuality)
        assertEquals(DailyEntryOptions.ENERGY_HIGH, viewModel.uiState.value!!.energyLevel)

        viewModel.toggleSleepQuality(DailyEntryOptions.SLEEP_TIRED)
        assertEquals(DailyEntryOptions.SLEEP_TIRED, viewModel.uiState.value!!.sleepQuality)
        assertEquals(DailyEntryOptions.ENERGY_HIGH, viewModel.uiState.value!!.energyLevel)

        viewModel.toggleEnergyLevel(DailyEntryOptions.ENERGY_HIGH)
        assertNull(viewModel.uiState.value!!.energyLevel)
        assertEquals(DailyEntryOptions.SLEEP_TIRED, viewModel.uiState.value!!.sleepQuality)
    }

    @Test
    fun `preserves non-chip imported sleep, energy, and symptom values unless explicitly replaced`() {
        dailyEntryRepository.seed(
            DailyEntry(
                date = targetDate,
                mood = null,
                energyLevel = "moderate",
                sleepQuality = "average",
                symptoms = listOf("custom_imported_symptom", DailyEntryOptions.SYMPTOM_CRAMPS),
                freeformNote = "Imported note"
            )
        )

        viewModel.loadDate(targetDate)
        viewModel.toggleSymptom(DailyEntryOptions.SYMPTOM_HEADACHE)
        viewModel.toggleSymptom(DailyEntryOptions.SYMPTOM_CRAMPS)

        val state = viewModel.uiState.value!!
        assertEquals("average", state.sleepQuality)
        assertEquals("moderate", state.energyLevel)
        assertEquals(setOf("custom_imported_symptom", DailyEntryOptions.SYMPTOM_HEADACHE), state.symptoms)
    }

    @Test
    fun `commitChangesIfNeeded skips save when clean and is idempotent on double commit`() {
        viewModel.loadDate(targetDate)
        assertFalse(viewModel.commitChangesIfNeeded())
        assertEquals(0, dailyEntryRepository.saveCallCount)

        viewModel.setFreeformNote("Updated")
        assertTrue(viewModel.commitChangesIfNeeded())
        assertEquals(1, dailyEntryRepository.saveCallCount)
        assertFalse(viewModel.uiState.value!!.isDirty)

        assertFalse(viewModel.commitChangesIfNeeded())
        assertEquals(1, dailyEntryRepository.saveCallCount)
    }

    @Test
    fun `reverting edits to initial state or typing whitespace-only note on clean day skips save`() {
        viewModel.loadDate(targetDate)

        viewModel.toggleMood(DailyEntryOptions.MOOD_PLEASANT)
        assertTrue(viewModel.uiState.value!!.isDirty)
        viewModel.toggleMood(DailyEntryOptions.MOOD_PLEASANT)
        assertFalse(viewModel.uiState.value!!.isDirty)

        viewModel.setFreeformNote("   \n\t ")
        assertFalse(viewModel.uiState.value!!.isDirty)

        assertFalse(viewModel.commitChangesIfNeeded())
        assertEquals(0, dailyEntryRepository.saveCallCount)
    }

    @Test
    fun `toggling existing non-MEDIUM period off and back on preserves saved flow intensity`() {
        periodRepository.seed(
            PeriodLog(id = 7L, date = targetDate, flowIntensity = FlowIntensity.HEAVY, isConfirmed = true)
        )

        viewModel.loadDate(targetDate)
        assertEquals(FlowIntensity.HEAVY, viewModel.uiState.value!!.flowIntensity)

        viewModel.setPeriodActive(false)
        assertTrue(viewModel.uiState.value!!.isDirty)

        viewModel.setPeriodActive(true)
        assertEquals(FlowIntensity.HEAVY, viewModel.uiState.value!!.flowIntensity)
        assertFalse(viewModel.uiState.value!!.isDirty)
    }

    @Test
    fun `toggleSymptom removes all case-variant duplicates of a symptom`() {
        dailyEntryRepository.seed(
            DailyEntry(
                date = targetDate,
                mood = null,
                energyLevel = null,
                sleepQuality = null,
                symptoms = listOf("Cramps", "cramps", "headache"),
                freeformNote = null
            )
        )

        viewModel.loadDate(targetDate)
        viewModel.toggleSymptom(DailyEntryOptions.SYMPTOM_CRAMPS)

        assertEquals(setOf("headache"), viewModel.uiState.value!!.symptoms)
    }

    @Test
    fun `commitChangesIfNeeded persists and deletes periodLog alongside dailyEntry`() {
        viewModel.loadDate(targetDate)
        viewModel.setPeriodActive(true)
        viewModel.setFlowIntensity(FlowIntensity.SPOTTING)

        assertTrue(viewModel.commitChangesIfNeeded())
        assertEquals(FlowIntensity.SPOTTING, dailyEntryRepository.lastSavedPeriodLog?.flowIntensity)

        viewModel.setPeriodActive(false)
        assertTrue(viewModel.commitChangesIfNeeded())
        assertNull(dailyEntryRepository.lastSavedPeriodLog)
    }

    @Test
    fun `energy single-select toggles high to low to null`() {
        viewModel.loadDate(targetDate)

        viewModel.toggleEnergyLevel(DailyEntryOptions.ENERGY_HIGH)
        assertEquals(DailyEntryOptions.ENERGY_HIGH, viewModel.uiState.value!!.energyLevel)

        viewModel.toggleEnergyLevel(DailyEntryOptions.ENERGY_LOW)
        assertEquals(DailyEntryOptions.ENERGY_LOW, viewModel.uiState.value!!.energyLevel)

        viewModel.toggleEnergyLevel(DailyEntryOptions.ENERGY_LOW)
        assertNull(viewModel.uiState.value!!.energyLevel)
    }

    @Test
    fun `legacy sleepQuality is preserved untouched when saving edits to mood, energy, and symptoms`() {
        dailyEntryRepository.seed(
            DailyEntry(
                date = targetDate,
                mood = null,
                energyLevel = null,
                sleepQuality = DailyEntryOptions.SLEEP_WELL_RESTED,
                symptoms = emptyList(),
                freeformNote = null
            )
        )

        viewModel.loadDate(targetDate)
        viewModel.toggleMood(DailyEntryOptions.MOOD_PLEASANT)
        viewModel.toggleEnergyLevel(DailyEntryOptions.ENERGY_HIGH)
        viewModel.toggleSymptom(DailyEntryOptions.SYMPTOM_FATIGUE)

        assertTrue(viewModel.commitChangesIfNeeded())
        val persisted = dailyEntryRepository.getEntryByDate(targetDate)!!
        assertEquals(DailyEntryOptions.SLEEP_WELL_RESTED, persisted.sleepQuality)
        assertEquals(DailyEntryOptions.MOOD_PLEASANT, persisted.mood)
        assertEquals(DailyEntryOptions.ENERGY_HIGH, persisted.energyLevel)
        assertEquals(listOf(DailyEntryOptions.SYMPTOM_FATIGUE), persisted.symptoms)
    }

    @Test
    fun `swinging mood persists and re-hydrates on reload`() {
        viewModel.loadDate(targetDate)
        viewModel.toggleMood(DailyEntryOptions.MOOD_SWINGING)
        assertEquals(DailyEntryOptions.MOOD_SWINGING, viewModel.uiState.value!!.mood)
        assertTrue(viewModel.commitChangesIfNeeded())
        assertEquals("swinging", dailyEntryRepository.getEntryByDate(targetDate)?.mood)

        val reloadedViewModel = DailyEntryViewModel(
            GetDailyRecordUseCase(periodRepository, dailyEntryRepository),
            SaveDailyRecordUseCase(dailyEntryRepository)
        )
        reloadedViewModel.loadDate(targetDate)
        assertEquals(DailyEntryOptions.MOOD_SWINGING, reloadedViewModel.uiState.value!!.mood)

        reloadedViewModel.toggleMood(DailyEntryOptions.MOOD_SWINGING)
        assertNull(reloadedViewModel.uiState.value!!.mood)
    }

    @Test
    fun `physical and digestive symptoms persist together while preserving existing and imported keys`() {
        dailyEntryRepository.seed(
            DailyEntry(
                date = targetDate,
                mood = null,
                energyLevel = null,
                sleepQuality = null,
                symptoms = listOf(
                    DailyEntryOptions.SYMPTOM_CRAMPS,
                    DailyEntryOptions.SYMPTOM_BACKACHE,
                    DailyEntryOptions.SYMPTOM_BLOATING,
                    DailyEntryOptions.SYMPTOM_HEADACHE,
                    DailyEntryOptions.SYMPTOM_TENDER_BREASTS,
                    "custom_imported"
                ),
                freeformNote = null
            )
        )

        viewModel.loadDate(targetDate)
        val newPhysical = listOf(
            DailyEntryOptions.SYMPTOM_ACNE,
            DailyEntryOptions.SYMPTOM_FATIGUE,
            DailyEntryOptions.SYMPTOM_INSOMNIA,
            DailyEntryOptions.SYMPTOM_SPOTTING,
            DailyEntryOptions.SYMPTOM_FEEL_GOOD
        )
        val newDigestive = listOf(
            DailyEntryOptions.SYMPTOM_NAUSEA,
            DailyEntryOptions.SYMPTOM_CONSTIPATION,
            DailyEntryOptions.SYMPTOM_DIARRHEA,
            DailyEntryOptions.SYMPTOM_GAS,
            DailyEntryOptions.SYMPTOM_STOMACH_PAIN,
            DailyEntryOptions.SYMPTOM_REFLUX
        )
        (newPhysical + newDigestive).forEach { viewModel.toggleSymptom(it) }

        assertTrue(viewModel.commitChangesIfNeeded())

        val expectedSymptoms = setOf(
            "cramps", "backache", "bloating", "headache", "tender_breasts", "custom_imported",
            "acne", "fatigue", "insomnia", "spotting", "feel_good",
            "nausea", "constipation", "diarrhea", "gas", "stomach_pain", "reflux"
        )
        val persisted = dailyEntryRepository.getEntryByDate(targetDate)!!
        assertEquals(expectedSymptoms, persisted.symptoms.toSet())

        val reloadedViewModel = DailyEntryViewModel(
            GetDailyRecordUseCase(periodRepository, dailyEntryRepository),
            SaveDailyRecordUseCase(dailyEntryRepository)
        )
        reloadedViewModel.loadDate(targetDate)
        assertEquals(expectedSymptoms, reloadedViewModel.uiState.value!!.symptoms)
    }

    private class FakePeriodRepository : PeriodRepository {
        private val logs = mutableListOf<PeriodLog>()

        fun seed(log: PeriodLog) {
            logs.removeAll { it.date == log.date }
            logs.add(log)
        }

        override fun getLogsByDateRange(startDate: LocalDate, endDate: LocalDate) = emptyList<PeriodLog>()
        override fun getAllLogs() = logs.toList()
        override fun getLogByDate(date: LocalDate) = logs.firstOrNull { it.date == date }
        override fun hasAnyLogs() = logs.isNotEmpty()
    }

    private class FakeDailyEntryRepository : DailyEntryRepository {
        private val entries = mutableListOf<DailyEntry>()
        var saveCallCount = 0
        var lastSavedPeriodLog: PeriodLog? = null

        fun seed(entry: DailyEntry) {
            entries.add(entry)
        }

        override fun getEntriesByDateRange(startDate: LocalDate, endDate: LocalDate) = emptyList<DailyEntry>()
        override fun getEntryByDate(date: LocalDate) = entries.firstOrNull { it.date == date }
        override fun hasAnyEntries() = entries.isNotEmpty()
        override fun saveDailyRecord(date: LocalDate, entry: DailyEntry?, periodLog: PeriodLog?) {
            saveCallCount++
            lastSavedPeriodLog = periodLog
            if (entry != null) {
                entries.removeAll { it.date == date }
                entries.add(entry)
            } else {
                entries.removeAll { it.date == date }
            }
        }

        override fun applyHistoricalImport(
            entriesToUpsert: List<DailyEntry>,
            periodLogsToWrite: List<PeriodLog>,
            overwriteExistingPeriodLogs: Boolean
        ) {}
    }
}
