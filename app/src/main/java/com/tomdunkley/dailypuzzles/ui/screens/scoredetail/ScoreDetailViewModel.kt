package com.tomdunkley.dailypuzzles.ui.screens.scoredetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomdunkley.dailypuzzles.data.auth.AuthRepository
import com.tomdunkley.dailypuzzles.data.boggle.BoggleSolver
import com.tomdunkley.dailypuzzles.data.network.dto.AllWordDto
import com.tomdunkley.dailypuzzles.data.network.dto.ScoreDetailDto
import com.tomdunkley.dailypuzzles.data.network.toUserMessage
import com.tomdunkley.dailypuzzles.data.unlimited.UnlimitedPuzzleGenerator
import com.tomdunkley.dailypuzzles.ui.screens.boggle.scoreForWord
import com.tomdunkley.dailypuzzles.ui.screens.roots.RootsPuzzle
import com.tomdunkley.dailypuzzles.ui.screens.roots.RootsPuzzleGenerator
import com.tomdunkley.dailypuzzles.ui.screens.roots.RootsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ScoreDetailUiState {
    data object Loading : ScoreDetailUiState
    data class Error(val message: String) : ScoreDetailUiState
    data class Loaded(
        val detail: ScoreDetailDto,
        val isOwnScore: Boolean,
        val routesPuzzle: RootsPuzzle? = null,
    ) : ScoreDetailUiState
}

sealed interface AllWordsState {
    data object Idle : AllWordsState
    data object Loading : AllWordsState
    data class Loaded(val words: List<AllWordDto>) : AllWordsState
    data class Error(val message: String) : AllWordsState
}

class ScoreDetailViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<ScoreDetailUiState>(ScoreDetailUiState.Loading)
    val uiState: StateFlow<ScoreDetailUiState> = _uiState.asStateFlow()

    private val _allWordsState = MutableStateFlow<AllWordsState>(AllWordsState.Idle)
    val allWordsState: StateFlow<AllWordsState> = _allWordsState.asStateFlow()

    fun load(puzzleId: String, userId: String) {
        viewModelScope.launch {
            _uiState.value = ScoreDetailUiState.Loading
            runCatching {
                val service = AuthRepository.apiServiceForCurrentSession()
                val me = service.getMyProfile()
                val detail = if (puzzleId.startsWith("ch_")) {
                    service.getChallengeResult(puzzleId, userId)
                } else {
                    service.getScoreDetail(puzzleId, userId)
                }
                detail to (me.userId == userId)
            }.onSuccess { (detail, isOwnScore) ->
                val routesPuzzle = when {
                    detail.game != "routes" || detail.locked -> null
                    puzzleId.startsWith("ch_") -> {
                        val seed = detail.seed
                        val gridSize = detail.gridSize
                        if (seed.isNullOrEmpty() || gridSize == null) null
                        else withContext(Dispatchers.Default) {
                            RootsPuzzleGenerator.generate(UnlimitedPuzzleGenerator.seedCodeToLong(seed), gridSize)
                        }
                    }
                    else -> {
                        val dateStr = puzzleId.substringAfter("_")
                        val gridSize = RootsViewModel.gridSizeForDate(dateStr)
                        val seed = RootsViewModel.seedFromPuzzleId(puzzleId)
                        withContext(Dispatchers.Default) { RootsPuzzleGenerator.generate(seed, gridSize) }
                    }
                }
                _uiState.value = ScoreDetailUiState.Loaded(detail, isOwnScore, routesPuzzle)
            }.onFailure {
                _uiState.value = ScoreDetailUiState.Error(it.toUserMessage("Couldn't load that score"))
            }
        }
    }

    fun loadAllWords(puzzleId: String) {
        if (_allWordsState.value is AllWordsState.Loaded) return
        if (puzzleId.startsWith("ch_")) {
            val board = (_uiState.value as? ScoreDetailUiState.Loaded)?.detail?.board
            if (board != null) {
                viewModelScope.launch(Dispatchers.Default) {
                    _allWordsState.value = AllWordsState.Loading
                    val words = BoggleSolver.findAllWords(board).map { AllWordDto(word = it, score = scoreForWord(it)) }
                    _allWordsState.value = AllWordsState.Loaded(words)
                }
                return
            }
        }
        viewModelScope.launch {
            _allWordsState.value = AllWordsState.Loading
            runCatching {
                AuthRepository.apiServiceForCurrentSession().getPuzzleAllWords(puzzleId)
            }.onSuccess { response ->
                _allWordsState.value = AllWordsState.Loaded(response.words)
            }.onFailure {
                _allWordsState.value = AllWordsState.Error(it.toUserMessage("Couldn't load word list"))
            }
        }
    }
}
