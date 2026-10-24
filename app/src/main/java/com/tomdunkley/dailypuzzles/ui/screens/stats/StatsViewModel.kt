package com.tomdunkley.dailypuzzles.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomdunkley.dailypuzzles.data.network.ApiClient
import com.tomdunkley.dailypuzzles.data.network.dto.UserStatsDto
import com.tomdunkley.dailypuzzles.data.network.toUserMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface StatsUiState {
    data object Loading : StatsUiState
    data class Error(val message: String) : StatsUiState
    data class Loaded(val stats: UserStatsDto) : StatsUiState
}

class StatsViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<StatsUiState>(StatsUiState.Loading)
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    fun load() {
        if (_uiState.value is StatsUiState.Loaded) return
        viewModelScope.launch {
            _uiState.value = StatsUiState.Loading
            runCatching { ApiClient.authenticatedService.getMyStats() }
                .onSuccess { _uiState.value = StatsUiState.Loaded(it) }
                .onFailure { _uiState.value = StatsUiState.Error(it.toUserMessage("Couldn't load your stats")) }
        }
    }
}
