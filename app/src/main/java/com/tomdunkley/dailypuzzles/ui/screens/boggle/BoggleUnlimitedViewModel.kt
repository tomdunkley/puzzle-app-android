package com.tomdunkley.dailypuzzles.ui.screens.boggle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomdunkley.dailypuzzles.audio.SoundFeedback
import com.tomdunkley.dailypuzzles.data.auth.AuthRepository
import com.tomdunkley.dailypuzzles.data.auth.AuthState
import com.tomdunkley.dailypuzzles.data.network.ApiClient
import com.tomdunkley.dailypuzzles.data.network.dto.UserProfileDto
import com.tomdunkley.dailypuzzles.data.boggle.BoggleDictionary
import com.tomdunkley.dailypuzzles.data.boggle.BoggleSolver
import com.tomdunkley.dailypuzzles.data.network.dto.ChallengePlayRequestDto
import com.tomdunkley.dailypuzzles.data.network.dto.ChallengePlayResultDto
import com.tomdunkley.dailypuzzles.data.unlimited.UnlimitedHighScoreStore
import com.tomdunkley.dailypuzzles.data.unlimited.UnlimitedPuzzleGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val UNLIMITED_DURATION_SECONDS = 90

class BoggleUnlimitedViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<BoggleUiState>(BoggleUiState.Loading)
    val uiState: StateFlow<BoggleUiState> = _uiState.asStateFlow()

    private val _seed = MutableStateFlow("")
    val seed: StateFlow<String> = _seed.asStateFlow()

    /** True while the seed intro screen should be shown (before the game starts). */
    private val _showIntro = MutableStateFlow(false)
    val showIntro: StateFlow<Boolean> = _showIntro.asStateFlow()

    private val _isNewBestScore = MutableStateFlow(false)
    val isNewBestScore: StateFlow<Boolean> = _isNewBestScore.asStateFlow()

    /** Board from the most recently completed game, for the VIEW BOARD button. */
    private val _boardForResults = MutableStateFlow<List<String>>(emptyList())
    val boardForResults: StateFlow<List<String>> = _boardForResults.asStateFlow()

    private val _challengePlayResult = MutableStateFlow<ChallengePlayResultDto?>(null)
    val challengePlayResult: StateFlow<ChallengePlayResultDto?> = _challengePlayResult.asStateFlow()

    private var challengeId: String? = null
    private var isChallengeModeSetUp = false

    sealed interface AllWordsState {
        data object Idle : AllWordsState
        data object Computing : AllWordsState
        data class Done(val words: List<String>) : AllWordsState
    }

    private val _allWordsState = MutableStateFlow<AllWordsState>(AllWordsState.Idle)
    val allWordsState: StateFlow<AllWordsState> = _allWordsState.asStateFlow()

    fun computeAllWords(board: List<String>) {
        if (_allWordsState.value is AllWordsState.Computing) return
        viewModelScope.launch(Dispatchers.Default) {
            _allWordsState.value = AllWordsState.Computing
            _allWordsState.value = AllWordsState.Done(BoggleSolver.findAllWords(board))
        }
    }

    fun resetAllWords() { _allWordsState.value = AllWordsState.Idle }

    /** The signed-in user's profile, for marking their found words with their avatar. */
    private val _myProfile = MutableStateFlow<UserProfileDto?>(null)
    val myProfile: StateFlow<UserProfileDto?> = _myProfile.asStateFlow()

    init {
        val auth = AuthRepository.state.value
        if (auth is AuthState.SignedIn || auth is AuthState.SignedInUnverified) {
            viewModelScope.launch {
                runCatching { ApiClient.authenticatedService.getMyProfile() }
                    .onSuccess { _myProfile.value = it }
            }
        }
    }

    private var currentBoard = emptyList<String>()
    private var timerJob: Job? = null

    fun setupChallengeMode(id: String, board: List<String>) {
        isChallengeModeSetUp = true
        challengeId = id
        currentBoard = board
        _showIntro.value = false
        _uiState.value = BoggleUiState.Loading
    }

    fun loadPuzzle() {
        if (_seed.value.isNotEmpty() || isChallengeModeSetUp) return
        prepareNewGame()
    }

    fun newGame() {
        timerJob?.cancel()
        prepareNewGame()
    }

    fun setSeed(newCode: String) {
        _seed.value = newCode
        currentBoard = UnlimitedPuzzleGenerator.generateBoggleBoard(UnlimitedPuzzleGenerator.seedCodeToLong(newCode))
    }

    private fun prepareNewGame() {
        val newCode = UnlimitedPuzzleGenerator.generateSeedCode()
        _seed.value = newCode
        currentBoard = UnlimitedPuzzleGenerator.generateBoggleBoard(UnlimitedPuzzleGenerator.seedCodeToLong(newCode))
        _showIntro.value = true
        _uiState.value = BoggleUiState.Loading
        _allWordsState.value = AllWordsState.Idle
    }

    fun startGame() {
        _showIntro.value = false
        _uiState.value = BoggleUiState.Playing(board = currentBoard, secondsRemaining = UNLIMITED_DURATION_SECONDS)
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val current = _uiState.value as? BoggleUiState.Playing ?: return@launch
                if (current.isPaused) continue
                if (current.secondsRemaining <= 1) {
                    _uiState.value = current.copy(secondsRemaining = 0)
                    submitResult()
                    return@launch
                }
                _uiState.value = current.copy(secondsRemaining = current.secondsRemaining - 1)
            }
        }
    }

    fun persistProgress() {
        val state = _uiState.value as? BoggleUiState.Playing ?: return
        timerJob?.cancel()
        _uiState.value = state.copy(isPaused = true, selectedPath = emptyList(), wordFeedback = null)
    }

    fun resume() {
        val state = _uiState.value as? BoggleUiState.Playing ?: return
        if (!state.isPaused) return
        _uiState.value = state.copy(isPaused = false)
        startTimer()
    }

    fun finishEarly() {
        timerJob?.cancel()
        submitResult()
    }

    fun onCellDragged(index: Int) {
        val state = _uiState.value as? BoggleUiState.Playing ?: return
        if (state.isPaused) return
        val path = state.selectedPath
        when {
            path.isEmpty() -> _uiState.value = state.copy(selectedPath = listOf(index), wordFeedback = null)
            path.last() == index -> Unit
            index in path -> {
                val cutIdx = path.indexOf(index)
                _uiState.value = state.copy(selectedPath = path.subList(0, cutIdx + 1))
            }
            areAdjacent(path.last(), index) -> {
                _uiState.value = state.copy(selectedPath = path + index)
            }
        }
    }

    fun onDragEnded() {
        val state = _uiState.value as? BoggleUiState.Playing ?: return
        val path = state.selectedPath
        if (path.isEmpty()) return
        val word = path.joinToString("") { state.board[it] }
        _uiState.value = state.copy(selectedPath = emptyList())

        when {
            word.length < 4 -> {
                SoundFeedback.incorrect()
                showWordFeedback(word, WordFeedbackType.TOO_SHORT)
            }
            word in state.foundWords -> {
                SoundFeedback.incorrect()
                showWordFeedback(word, WordFeedbackType.DUPLICATE)
            }
            else -> {
                viewModelScope.launch {
                    val isValid = BoggleDictionary.contains(word)
                    val current = _uiState.value as? BoggleUiState.Playing ?: return@launch
                    if (isValid && word !in current.foundWords) {
                        SoundFeedback.correct()
                        _uiState.value = current.copy(
                            foundWords = current.foundWords + word,
                            wordFeedback = WordFeedback(word, WordFeedbackType.CORRECT),
                        )
                        delay(800)
                        val after = _uiState.value as? BoggleUiState.Playing ?: return@launch
                        if (after.wordFeedback?.word == word && after.wordFeedback.type == WordFeedbackType.CORRECT) {
                            _uiState.value = after.copy(wordFeedback = null)
                        }
                    } else if (!isValid) {
                        SoundFeedback.incorrect()
                        showWordFeedback(word, WordFeedbackType.INCORRECT)
                    }
                }
            }
        }
    }

    private fun showWordFeedback(word: String, type: WordFeedbackType) {
        val current = _uiState.value as? BoggleUiState.Playing ?: return
        _uiState.value = current.copy(wordFeedback = WordFeedback(word, type))
        viewModelScope.launch {
            delay(1000)
            val after = _uiState.value as? BoggleUiState.Playing ?: return@launch
            if (after.wordFeedback?.word == word) {
                _uiState.value = after.copy(wordFeedback = null)
            }
        }
    }

    private fun submitResult() {
        val state = _uiState.value as? BoggleUiState.Playing ?: return
        _boardForResults.value = currentBoard
        val score = estimatedScoreForWords(state.foundWords)
        val elapsed = UNLIMITED_DURATION_SECONDS - state.secondsRemaining
        val cid = challengeId
        if (cid != null) {
            _uiState.value = BoggleUiState.Results(
                score = score,
                validWords = state.foundWords,
                rankToday = 0,
                currentStreak = 0,
                puzzleId = cid,
                date = "",
            )
            viewModelScope.launch {
                runCatching {
                    AuthRepository.apiServiceForCurrentSession().submitChallengePlay(
                        cid,
                        ChallengePlayRequestDto(
                            durationSeconds = elapsed,
                            words = state.foundWords.toList(),
                        ),
                    )
                }.onSuccess { result ->
                    _challengePlayResult.value = result
                }
            }
        } else {
            val prevHighScore = UnlimitedHighScoreStore.boggleHighScore
            UnlimitedHighScoreStore.updateBoggleScore(score, _seed.value, state.foundWords, currentBoard)
            _isNewBestScore.value = score > 0 && (prevHighScore == -1 || score > prevHighScore)
            _uiState.value = BoggleUiState.Results(
                score = score,
                validWords = state.foundWords,
                rankToday = 0,
                currentStreak = 0,
                puzzleId = "boggle_practice_${_seed.value}",
                date = "",
            )
        }
    }

    val practiceHighScore: Int get() = UnlimitedHighScoreStore.boggleHighScore
    val practiceHighScoreWordCount: Int get() = UnlimitedHighScoreStore.boggleHighScoreWords.size
    val practiceHighScoreSeed: String get() = UnlimitedHighScoreStore.boggleHighScoreSeed

    fun highScoreBoard(): List<String> {
        UnlimitedHighScoreStore.boggleHighScoreBoard.takeIf { it.isNotEmpty() }?.let { return it }
        val seed = UnlimitedHighScoreStore.boggleHighScoreSeed
        return if (seed.isNotEmpty()) {
            UnlimitedPuzzleGenerator.generateLegacyBoggleBoard(UnlimitedPuzzleGenerator.seedCodeToLong(seed))
        } else emptyList()
    }

    fun highScoreWords(): List<String> = UnlimitedHighScoreStore.boggleHighScoreWords

    override fun onCleared() {
        timerJob?.cancel()
    }
}
