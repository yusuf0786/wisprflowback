package com.wisprflowback.app.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wisprflowback.app.WisprFlowApplication
import com.wisprflowback.app.core.model.HistoryEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WisprFlowApplication

    val entries: StateFlow<List<HistoryEntry>> = app.historyRepository.entries
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun deleteEntry(id: Long) = viewModelScope.launch {
        app.historyRepository.deleteById(id)
    }

    fun deleteAll() = viewModelScope.launch {
        app.historyRepository.deleteAll(app.authRepository.state.value.account?.uid)
    }

    suspend fun exportJson(): String = app.historyRepository.exportAsJson()
}
