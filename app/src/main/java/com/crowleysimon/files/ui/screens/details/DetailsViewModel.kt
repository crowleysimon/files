package com.crowleysimon.files.ui.screens.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.FileRepository
import com.crowleysimon.files.domain.FileDetails
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DetailsState {
    data object Loading : DetailsState
    data class Ready(val details: FileDetails) : DetailsState
    data object NotFound : DetailsState
}

@HiltViewModel
class DetailsViewModel @Inject constructor(
    private val repository: FileRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<DetailsState>(DetailsState.Loading)
    val state: StateFlow<DetailsState> = _state.asStateFlow()

    fun load(path: String) {
        viewModelScope.launch {
            _state.value = DetailsState.Loading
            val details = repository.details(path)
            _state.value = if (details == null) DetailsState.NotFound else DetailsState.Ready(details)
        }
    }
}
