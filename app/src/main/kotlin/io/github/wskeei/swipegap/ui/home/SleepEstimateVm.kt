package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.R
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

internal class SleepEstimateVm(private val repository: SleepEstimateRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(SleepEstimateUiState())
    val state = mutableState.asStateFlow()
    private var refreshJob: Job? = null

    fun refresh() {
        if (state.value.saving) return
        refreshJob?.cancel()
        mutableState.update { it.copy(loading = true, loadError = false) }
        refreshJob = viewModelScope.launch { load() }
    }

    private suspend fun load() {
        try {
            val data = withContext(Dispatchers.IO) {
                val supported = repository.supportsAutomatic
                val tracking = repository.isTrackingEnabled()
                val rows = repository.loadRecent(days = 14).map { SleepDayPresentation.from(it) }
                SleepScreenData(supported, tracking, rows, SleepTrendPresentation.from(rows))
            }
            mutableState.update { it.copy(data = data, loading = false, loadError = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mutableState.update { it.copy(loading = false, loadError = true) }
        }
    }

    fun edit(row: SleepDayPresentation) {
        if (state.value.saving) return
        mutableState.update { it.copy(draft = SleepCorrectionDraft.from(row.day), editError = null) }
    }

    fun changeDraft(update: (SleepCorrectionDraft) -> SleepCorrectionDraft) {
        if (state.value.saving) return
        mutableState.update { it.copy(draft = it.draft?.let(update), editError = null) }
    }

    fun closeEditor() {
        if (state.value.saving) return
        mutableState.update { it.copy(draft = null, editError = null) }
    }

    fun save() {
        val draft = state.value.draft ?: return
        when (val resolution = draft.resolve(Instant.now())) {
            is SleepCorrectionResolution.Valid -> persist {
                repository.setCorrection(draft.wakeDate, resolution.bedtime, resolution.wakeTime)
            }
            is SleepCorrectionResolution.Invalid -> mutableState.update { it.copy(editError = resolution.message) }
        }
    }

    fun reset(date: LocalDate) = persist { repository.clearCorrection(date) }

    fun setTracking(enabled: Boolean) = persist(trackingChange = true) {
        repository.setTrackingEnabled(enabled)
    }

    private fun persist(trackingChange: Boolean = false, action: suspend () -> Unit) {
        if (state.value.saving) return
        refreshJob?.cancel()
        mutableState.update { it.copy(saving = true, editError = null, trackingError = false) }
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.update {
                    it.copy(
                        saving = false,
                        loading = false,
                        editError = if (trackingChange) null else io.github.wskeei.swipegap.app.getString(R.string.i18n_home_could_not_update_the_record_try_again),
                        trackingError = trackingChange,
                    )
                }
                return@launch
            }
            mutableState.update {
                it.copy(draft = it.draft.takeIf { trackingChange }, loading = true, loadError = false)
            }
            load()
            mutableState.update { it.copy(saving = false) }
        }
    }
}

internal data class SleepEstimateUiState(
    val data: SleepScreenData? = null,
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val saving: Boolean = false,
    val draft: SleepCorrectionDraft? = null,
    val editError: String? = null,
    val trackingError: Boolean = false,
)

internal data class SleepScreenData(
    val supportsAutomatic: Boolean,
    val trackingEnabled: Boolean,
    val rows: List<SleepDayPresentation>,
    val trend: SleepTrendPresentation,
)
