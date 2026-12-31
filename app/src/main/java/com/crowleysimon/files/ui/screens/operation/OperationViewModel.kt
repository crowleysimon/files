package com.crowleysimon.files.ui.screens.operation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.OperationCoordinator
import com.crowleysimon.files.data.OperationReport
import com.crowleysimon.files.data.OperationStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface OperationState {
    data object Idle : OperationState
    data class Running(val done: Int, val total: Int, val current: String) : OperationState
    data class Cancelling(val done: Int, val total: Int, val current: String) : OperationState
    data class Done(val report: OperationReport) : OperationState
    data class Failed(val message: String?) : OperationState
}

@HiltViewModel
class OperationViewModel @Inject constructor(private val coordinator: OperationCoordinator) : ViewModel() {
    private val _state = MutableStateFlow<OperationState>(OperationState.Idle)
    val state: StateFlow<OperationState> = _state.asStateFlow()
    private val _operation = MutableStateFlow<Pair<Boolean, Boolean>?>(null)
    /** move and delete flags from the journal, never from an untrusted route payload. */
    val operation: StateFlow<Pair<Boolean, Boolean>?> = _operation.asStateFlow()
    private var observer: Job? = null

    fun start(id: String) {
        if (observer != null) return
        coordinator.start(id)
        observer = viewModelScope.launch {
            coordinator.observe(id).collect { journal ->
                if (journal == null) {
                    _state.value = OperationState.Failed("This operation is no longer available.")
                    return@collect
                }
                val report = OperationCoordinator.report(journal)
                val settled = report.succeeded.size + report.failed.size + report.partial.size
                val current = journal.entries.firstOrNull {
                    it.state !in setOf(com.crowleysimon.files.data.EntryStatus.SUCCEEDED,
                        com.crowleysimon.files.data.EntryStatus.FAILED, com.crowleysimon.files.data.EntryStatus.PARTIAL)
                }?.source?.substringAfterLast('/').orEmpty()
                _operation.value = (journal.operation.kind == "MOVE") to (journal.operation.kind == "DELETE")
                _state.value = when (journal.operation.state) {
                    OperationStatus.DONE -> OperationState.Done(report)
                    OperationStatus.CANCELLED -> OperationState.Done(report)
                    OperationStatus.CANCELLING -> OperationState.Cancelling(settled, journal.entries.size, current)
                    else -> OperationState.Running(settled, journal.entries.size, current)
                }
            }
        }
    }

    fun cancel(id: String) { viewModelScope.launch { coordinator.cancel(id) } }
    fun acknowledge(id: String) { viewModelScope.launch { coordinator.acknowledge(id) } }
}
