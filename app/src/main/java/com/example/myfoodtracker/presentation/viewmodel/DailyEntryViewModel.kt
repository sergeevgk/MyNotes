package com.example.myfoodtracker.presentation.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.myfoodtracker.domain.model.FlowIntensity
import com.example.myfoodtracker.domain.usecase.GetDailyRecordUseCase
import com.example.myfoodtracker.domain.usecase.SaveDailyRecordUseCase
import java.time.LocalDate
import java.util.Locale

/**
 * Context-free ViewModel holding draft state for [DailyEntryBottomSheet].
 */
class DailyEntryViewModel(
    private val getDailyRecordUseCase: GetDailyRecordUseCase,
    private val saveDailyRecordUseCase: SaveDailyRecordUseCase
) : ViewModel() {

    private data class NormalizedSnapshot(
        val isPeriodActive: Boolean,
        val flowIntensity: FlowIntensity?,
        val mood: String?,
        val sleepQuality: String?,
        val energyLevel: String?,
        val symptoms: Set<String>,
        val freeformNote: String?
    )

    private var loadedDate: LocalDate? = null
    private var hasExplicitFlowSelection: Boolean = false
    private var baselineSnapshot: NormalizedSnapshot? = null

    private val _uiState = MutableLiveData<DailyEntryUiState>()
    val uiState: LiveData<DailyEntryUiState> = _uiState

    fun loadDate(date: LocalDate) {
        if (loadedDate == date && _uiState.value != null) {
            return
        }
        loadedDate = date

        val record = getDailyRecordUseCase(date)
        val entry = record.dailyEntry
        val periodLog = record.periodLog
        hasExplicitFlowSelection = periodLog != null

        val initialState = DailyEntryUiState(
            date = date,
            isPeriodActive = periodLog != null,
            flowIntensity = periodLog?.flowIntensity ?: FlowIntensity.MEDIUM,
            mood = entry?.mood,
            sleepQuality = entry?.sleepQuality,
            energyLevel = entry?.energyLevel,
            symptoms = entry?.symptoms?.toCollection(LinkedHashSet()) ?: emptySet(),
            freeformNote = entry?.freeformNote.orEmpty(),
            isDirty = false
        )
        baselineSnapshot = initialState.toSnapshot()
        _uiState.value = initialState
    }

    fun setPeriodActive(active: Boolean) {
        val current = _uiState.value ?: return
        if (current.isPeriodActive == active) return

        val nextFlow = if (active && !hasExplicitFlowSelection) {
            FlowIntensity.MEDIUM
        } else {
            current.flowIntensity
        }
        publishState(
            current.copy(
                isPeriodActive = active,
                flowIntensity = nextFlow
            )
        )
    }

    fun setFlowIntensity(flow: FlowIntensity) {
        val current = _uiState.value ?: return
        hasExplicitFlowSelection = true
        if (current.isPeriodActive && current.flowIntensity == flow) return

        publishState(
            current.copy(
                isPeriodActive = true,
                flowIntensity = flow
            )
        )
    }

    fun toggleMood(moodKey: String) {
        val current = _uiState.value ?: return
        val nextMood = if (current.mood.equals(moodKey, ignoreCase = true)) null else moodKey
        if (current.mood == nextMood) return

        publishState(current.copy(mood = nextMood))
    }

    fun toggleSleepQuality(sleepKey: String) {
        val current = _uiState.value ?: return
        val nextSleep = if (current.sleepQuality.equals(sleepKey, ignoreCase = true)) null else sleepKey
        if (current.sleepQuality == nextSleep) return

        publishState(current.copy(sleepQuality = nextSleep))
    }

    fun toggleEnergyLevel(energyKey: String) {
        val current = _uiState.value ?: return
        val nextEnergy = if (current.energyLevel.equals(energyKey, ignoreCase = true)) null else energyKey
        if (current.energyLevel == nextEnergy) return

        publishState(current.copy(energyLevel = nextEnergy))
    }

    fun toggleSymptom(symptomKey: String) {
        val current = _uiState.value ?: return
        val nextSymptoms = LinkedHashSet(current.symptoms)
        if (nextSymptoms.any { it.equals(symptomKey, ignoreCase = true) }) {
            nextSymptoms.removeAll { it.equals(symptomKey, ignoreCase = true) }
        } else {
            nextSymptoms.add(symptomKey)
        }
        publishState(current.copy(symptoms = nextSymptoms))
    }

    fun setFreeformNote(text: String) {
        val current = _uiState.value ?: return
        if (current.freeformNote == text) return

        publishState(current.copy(freeformNote = text))
    }

    fun commitChangesIfNeeded(): Boolean {
        val current = _uiState.value ?: return false
        if (!current.isDirty) return false

        saveDailyRecordUseCase(
            date = current.date,
            isPeriodActive = current.isPeriodActive,
            flowIntensity = current.flowIntensity,
            mood = current.mood,
            sleepQuality = current.sleepQuality,
            energyLevel = current.energyLevel,
            symptoms = current.symptoms.toList(),
            freeformNote = current.freeformNote
        )
        baselineSnapshot = current.toSnapshot()
        _uiState.value = current.copy(isDirty = false)
        return true
    }

    private fun publishState(candidate: DailyEntryUiState) {
        val dirty = candidate.toSnapshot() != baselineSnapshot
        _uiState.value = candidate.copy(isDirty = dirty)
    }

    private fun DailyEntryUiState.toSnapshot(): NormalizedSnapshot = NormalizedSnapshot(
        isPeriodActive = isPeriodActive,
        flowIntensity = if (isPeriodActive) flowIntensity else null,
        mood = mood?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT),
        sleepQuality = sleepQuality?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT),
        energyLevel = energyLevel?.trim()?.takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT),
        symptoms = symptoms.mapNotNull { symptom ->
            symptom.trim().takeIf { it.isNotEmpty() }?.lowercase(Locale.ROOT)
        }.toSet(),
        freeformNote = freeformNote.takeIf { it.isNotBlank() }
    )
}
