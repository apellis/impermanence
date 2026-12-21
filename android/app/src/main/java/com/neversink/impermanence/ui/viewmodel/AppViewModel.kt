package com.neversink.impermanence.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CancellationException
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.neversink.impermanence.data.repository.DayRepository
import com.neversink.impermanence.data.repository.SettingsRepository
import com.neversink.impermanence.model.Day
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import java.io.IOException
import kotlinx.coroutines.launch

data class AppUiState(
    val days: List<Day> = emptyList(),
    val use24HourClock: Boolean = false,
    val loopDays: Boolean = true,
    val keepScreenAwakeDuringDay: Boolean = true,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class AppViewModel(
    private val dayRepository: DayRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.value = _uiState.value.copy(errorMessage = null, isLoading = true)
        viewModelScope.launch {
            combine(
                dayRepository.days,
                settingsRepository.use24HourClock,
                settingsRepository.loopDays,
                settingsRepository.keepScreenAwakeDuringDay
            ) { days, use24, loop, keepAwake ->
                AppUiState(
                    days = days,
                    use24HourClock = use24,
                    loopDays = loop,
                    keepScreenAwakeDuringDay = keepAwake,
                    isLoading = false
                )
            }.catch { error ->
                if (error !is IOException) throw error
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Check available storage and try again. Your original file has not been replaced."
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun addDay(day: Day) {
        viewModelScope.launch {
            dayRepository.addDay(day)
        }
    }

    fun updateDay(day: Day) {
        viewModelScope.launch {
            dayRepository.updateDay(day)
        }
    }

    var pendingImport by mutableStateOf<List<Day>?>(null)

    fun confirmImport(onComplete: (Exception?) -> Unit) {
        val days = pendingImport ?: return
        pendingImport = null
        viewModelScope.launch {
            val error = try {
                dayRepository.overwrite(days)
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                failure
            }
            onComplete(error)
        }
    }

    fun deleteDay(dayId: String) {
        viewModelScope.launch {
            dayRepository.deleteDay(dayId)
        }
    }

    fun restoreDay(day: Day, index: Int) {
        viewModelScope.launch {
            dayRepository.insertDay(day, index)
        }
    }

    fun moveDay(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            dayRepository.moveDay(fromIndex, toIndex)
        }
    }

    fun setUse24HourClock(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setUse24HourClock(enabled)
        }
    }

    fun setLoopDays(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setLoopDays(enabled)
        }
    }

    fun setKeepScreenAwakeDuringDay(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setKeepScreenAwakeDuringDay(enabled)
        }
    }

    fun duplicateDay(dayId: String) {
        val currentDay = _uiState.value.days.firstOrNull { it.id == dayId } ?: return
        val copy = currentDay.copy(
            id = java.util.UUID.randomUUID().toString(),
            name = "${currentDay.name} Copy"
        )
        addDay(copy)
    }

    @Suppress("UNCHECKED_CAST")
    companion object {
        fun provideFactory(
            dayRepository: DayRepository,
            settingsRepository: SettingsRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(AppViewModel::class.java)) {
                    return AppViewModel(dayRepository, settingsRepository) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class")
            }
        }
    }
}
