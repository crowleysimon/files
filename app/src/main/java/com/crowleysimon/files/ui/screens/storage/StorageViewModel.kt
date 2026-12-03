package com.crowleysimon.files.ui.screens.storage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crowleysimon.files.data.StorageLocations
import com.crowleysimon.files.di.IoDispatcher
import com.crowleysimon.files.domain.StorageUsage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class StorageViewModel @Inject constructor(
    private val locations: StorageLocations,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
    private val _usage = MutableStateFlow<List<StorageUsage>>(emptyList())
    val usage: StateFlow<List<StorageUsage>> = _usage.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _loading.value = true
            _usage.value = withContext(io) {
                locations.roots().mapNotNull(locations::usage)
            }
            _loading.value = false
        }
    }
}
