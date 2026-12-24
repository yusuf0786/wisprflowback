package com.wisprflowback.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wisprflowback.app.core.model.HistoryEntry
import com.wisprflowback.app.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(
    private val container: AppContainer
) : ViewModel() {

    val entries: StateFlow<List<HistoryEntry>> = container.historyRepository.entries
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun deleteEntry(id: Long) = viewModelScope.launch {
        container.historyRepository.deleteById(id)
    }

    fun deleteAll() = viewModelScope.launch {
        container.historyRepository.deleteAll(container.authRepository.state.value.account?.uid)
    }

    suspend fun exportJson(): String = container.historyRepository.exportAsJson()
}
