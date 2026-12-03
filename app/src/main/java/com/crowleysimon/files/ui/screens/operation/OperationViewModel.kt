package com.crowleysimon.files.ui.screens.operation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.FileOperations
import com.crowleysimon.files.data.OperationReport
import com.crowleysimon.files.data.RecentOpensRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface OperationState {
    data object Idle : OperationState
    data class Running(val done: Int, val total: Int, val current: String) : OperationState
    data class Done(val report: OperationReport) : OperationState
    data class Failed(val message: String?) : OperationState
}

@HiltViewModel
class OperationViewModel @Inject constructor(
    private val operations: FileOperations,
    private val recentOpens: RecentOpensRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<OperationState>(OperationState.Idle)
    val state: StateFlow<OperationState> = _state.asStateFlow()

    private var job: Job? = null
    private var started = false
    private var cancelRequested = false

    /**
     * A blank destination means delete. This keeps the small navigator's
     * Screen.Operation payload unchanged while still covering all three jobs.
     */
    fun start(sources: List<String>, destination: String, move: Boolean) {
        if (started) return
        started = true
        val total = sources.size
        if (sources.isEmpty()) {
            _state.value = OperationState.Done(OperationReport())
            return
        }
        val directories = sources.associateWith { File(it).isDirectory }
        job = viewModelScope.launch {
            try {
                _state.value = OperationState.Running(0, total, File(sources.first()).name)
                val progress: (Int, Int, String) -> Unit = { done, all, current ->
                    if (!cancelRequested) {
                        _state.value = OperationState.Running(done, all, current)
                    }
                }
                val report = when {
                    destination.isBlank() -> operations.delete(sources.map(::File), progress)
                    move -> operations.move(sources.map(::File), File(destination), progress)
                    else -> operations.copy(sources.map(::File), File(destination), progress)
                }
                if (!cancelRequested) {
                    updateRecentHistory(report, destination, move, directories)
                    _state.value = OperationState.Done(
                        if (cancelRequested) report.copy(cancelled = true) else report,
                    )
                }
            } catch (cancelled: CancellationException) {
                _state.value = OperationState.Done(OperationReport(cancelled = true))
                throw cancelled
            } catch (error: Exception) {
                _state.value = OperationState.Failed(error.message)
            }
        }
    }

    fun cancel() {
        if (!started || cancelRequested) return
        cancelRequested = true
        job?.cancel()
        _state.value = OperationState.Done(OperationReport(cancelled = true))
    }

    private suspend fun updateRecentHistory(
        report: OperationReport,
        destination: String,
        move: Boolean,
        directories: Map<String, Boolean>,
    ) {
        when {
            destination.isBlank() -> {
                report.succeeded.forEach { path ->
                    if (directories[path] == true) {
                        recentOpens.forgetUnder(path)
                    } else {
                        recentOpens.forget(listOf(path))
                    }
                }
            }
            move -> {
                report.succeeded.forEach { path ->
                    recentOpens.move(path, File(destination, File(path).name).path)
                }
            }
        }
    }
}
