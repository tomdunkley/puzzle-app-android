package com.tomdunkley.dailypuzzles.ui.screens.numbers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tomdunkley.dailypuzzles.audio.SoundFeedback
import com.tomdunkley.dailypuzzles.data.auth.AuthRepository
import com.tomdunkley.dailypuzzles.data.network.dto.ChallengePlayRequestDto
import com.tomdunkley.dailypuzzles.data.network.dto.ChallengePlayResultDto
import com.tomdunkley.dailypuzzles.data.network.dto.NumbersStepDto
import com.tomdunkley.dailypuzzles.data.numbers.NumbersTile
import com.tomdunkley.dailypuzzles.data.unlimited.UnlimitedHighScoreStore
import com.tomdunkley.dailypuzzles.data.unlimited.UnlimitedPuzzleGenerator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val UNLIMITED_DURATION_SECONDS = 90

private fun unlimitedLegalResult(a: Int, op: String, b: Int): Int? = when (op) {
    "+" -> a + b
    "*" -> a * b
    "-" -> if (a >= b) a - b else null
    "/" -> if (b != 0 && a % b == 0) a / b else null
    else -> null
}

private fun unlimitedIllegalCombineMessage(a: Int, op: String, b: Int): String = when (op) {
    "-" -> "$a can't be less than $b"
    "/" -> "$b doesn't go into $a"
    else -> "That doesn't work"
}

class NumbersUnlimitedViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<NumbersUiState>(NumbersUiState.Loading)
    val uiState: StateFlow<NumbersUiState> = _uiState.asStateFlow()

    private val _seed = MutableStateFlow("")
    val seed: StateFlow<String> = _seed.asStateFlow()

    /** True while the seed intro screen should be shown (before the game starts). */
    private val _showIntro = MutableStateFlow(false)
    val showIntro: StateFlow<Boolean> = _showIntro.asStateFlow()

    private val _isNewBestScore = MutableStateFlow(false)
    val isNewBestScore: StateFlow<Boolean> = _isNewBestScore.asStateFlow()

    private val _challengePlayResult = MutableStateFlow<ChallengePlayResultDto?>(null)
    val challengePlayResult: StateFlow<ChallengePlayResultDto?> = _challengePlayResult.asStateFlow()

    private var challengeId: String? = null
    private var isChallengeModeSetUp = false

    private var timerJob: Job? = null
    private var errorMessageJob: Job? = null
    private var nextTileId = 0
    private var originalNumbers = emptyList<Int>()
    private var pendingTarget = 0
    private var pendingSolution: List<NumbersStepDto> = emptyList()

    fun setupChallengeMode(id: String, numbers: List<Int>, target: Int) {
        isChallengeModeSetUp = true
        challengeId = id
        pendingTarget = target
        originalNumbers = numbers
        pendingSolution = emptyList()
        _showIntro.value = false
        _uiState.value = NumbersUiState.Loading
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
        val (target, numbers, solution) = UnlimitedPuzzleGenerator.generateSolvableNumbersPuzzle(UnlimitedPuzzleGenerator.seedCodeToLong(newCode))
        pendingTarget = target
        originalNumbers = numbers
        pendingSolution = solution
    }

    private fun prepareNewGame() {
        val newCode = UnlimitedPuzzleGenerator.generateSeedCode()
        _seed.value = newCode
        val (target, numbers, solution) = UnlimitedPuzzleGenerator.generateSolvableNumbersPuzzle(UnlimitedPuzzleGenerator.seedCodeToLong(newCode))
        pendingTarget = target
        originalNumbers = numbers
        pendingSolution = solution
        _showIntro.value = true
        _uiState.value = NumbersUiState.Loading
    }

    fun startGame() {
        _showIntro.value = false
        nextTileId = 0
        val tiles = originalNumbers.map { value -> NumbersTile(id = nextTileId++, value = value, steps = emptyList()) }
        val initialBest = tiles.minByOrNull { kotlin.math.abs(pendingTarget - it.value) }
        _uiState.value = NumbersUiState.Playing(
            target = pendingTarget,
            tiles = tiles,
            solution = pendingSolution,
            bestValue = initialBest?.value ?: 0,
            bestSteps = emptyList(),
            secondsRemaining = UNLIMITED_DURATION_SECONDS,
        )
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val current = _uiState.value as? NumbersUiState.Playing ?: return@launch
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
        val state = _uiState.value as? NumbersUiState.Playing ?: return
        timerJob?.cancel()
        _uiState.value = state.copy(isPaused = true, selectedTileId = null, pendingOp = null, errorMessage = null)
    }

    fun resume() {
        val state = _uiState.value as? NumbersUiState.Playing ?: return
        if (!state.isPaused) return
        _uiState.value = state.copy(isPaused = false)
        startTimer()
    }

    fun finishEarly() {
        timerJob?.cancel()
        submitResult()
    }

    fun selectTile(tileId: Int) {
        val state = _uiState.value as? NumbersUiState.Playing ?: return
        val op = state.pendingOp
        if (op == null) {
            SoundFeedback.tap()
            _uiState.value = state.copy(selectedTileId = if (state.selectedTileId == tileId) null else tileId)
            return
        }
        val firstId = state.selectedTileId ?: return
        if (tileId == firstId) {
            SoundFeedback.tap()
            _uiState.value = state.copy(selectedTileId = null, pendingOp = null)
            return
        }
        val a = state.tiles.firstOrNull { it.id == firstId } ?: return
        val b = state.tiles.firstOrNull { it.id == tileId } ?: return
        val result = unlimitedLegalResult(a.value, op, b.value)
        if (result == null) {
            SoundFeedback.incorrect()
            showErrorMessage(unlimitedIllegalCombineMessage(a.value, op, b.value))
            _uiState.value = state.copy(selectedTileId = null, pendingOp = null)
            return
        }
        applyCombine(state, a, b, op, result)
    }

    fun selectOperator(op: String) {
        val state = _uiState.value as? NumbersUiState.Playing ?: return
        if (state.selectedTileId == null) return
        SoundFeedback.tap()
        _uiState.value = state.copy(pendingOp = if (state.pendingOp == op) null else op)
    }

    private fun showErrorMessage(message: String) {
        val state = _uiState.value as? NumbersUiState.Playing ?: return
        _uiState.value = state.copy(errorMessage = message)
        errorMessageJob?.cancel()
        errorMessageJob = viewModelScope.launch {
            delay(2200)
            val current = _uiState.value as? NumbersUiState.Playing ?: return@launch
            if (current.errorMessage == message) {
                _uiState.value = current.copy(errorMessage = null)
            }
        }
    }

    private fun applyCombine(state: NumbersUiState.Playing, a: NumbersTile, b: NumbersTile, op: String, result: Int) {
        val step = NumbersStepDto(a = a.value, op = op, b = b.value, result = result)
        val resultTile = NumbersTile(id = nextTileId++, value = result, steps = a.steps + b.steps + step)
        val newTiles = state.tiles.filterNot { it.id == b.id }.map { if (it.id == a.id) resultTile else it }
        val newHistory = state.history + (resultTile.id to listOf(a, b))

        val improved = kotlin.math.abs(state.target - resultTile.value) < state.bestDistance
        _uiState.value = state.copy(
            tiles = newTiles,
            selectedTileId = null,
            pendingOp = null,
            history = newHistory,
            bestValue = if (improved) resultTile.value else state.bestValue,
            bestSteps = if (improved) resultTile.steps else state.bestSteps,
            allComputedValues = state.allComputedValues + result,
        )

        if (resultTile.value == state.target) {
            SoundFeedback.correct()
            timerJob?.cancel()
            submitResult()
        } else {
            SoundFeedback.tap()
        }
    }

    fun undo(tileId: Int) {
        val state = _uiState.value as? NumbersUiState.Playing ?: return
        val consumed = state.history[tileId] ?: return
        SoundFeedback.tap()
        _uiState.value = state.copy(
            tiles = state.tiles.filterNot { it.id == tileId } + consumed,
            history = state.history - tileId,
        )
    }

    fun reset() {
        val state = _uiState.value as? NumbersUiState.Playing ?: return
        val tiles = originalNumbers.map { value -> NumbersTile(id = nextTileId++, value = value, steps = emptyList()) }
        SoundFeedback.tap()
        _uiState.value = state.copy(
            tiles = tiles,
            selectedTileId = null,
            pendingOp = null,
            errorMessage = null,
            history = emptyMap(),
        )
    }

    private fun submitResult() {
        val state = _uiState.value as? NumbersUiState.Playing ?: return
        val elapsed = UNLIMITED_DURATION_SECONDS - state.secondsRemaining
        val cid = challengeId
        if (cid != null) {
            _uiState.value = NumbersUiState.Results(
                target = state.target,
                numbers = originalNumbers,
                resultValue = state.bestValue,
                steps = state.bestSteps,
                solution = pendingSolution,
                distance = state.bestDistance,
                durationSeconds = elapsed,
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
                            resultValue = state.bestValue,
                            steps = state.bestSteps.map { s ->
                                com.tomdunkley.dailypuzzles.data.network.dto.NumbersStepDto(
                                    a = s.a, op = s.op, b = s.b, result = s.result,
                                )
                            },
                        ),
                    )
                }.onSuccess { result ->
                    _challengePlayResult.value = result
                }
            }
        } else {
            val prevDist = UnlimitedHighScoreStore.numbersBestDistance
            val prevTime = UnlimitedHighScoreStore.numbersBestTimeSeconds
            UnlimitedHighScoreStore.updateNumbersDistance(state.bestDistance, elapsed, _seed.value, state.bestValue, state.bestSteps)
            _isNewBestScore.value = prevDist == -1 || state.bestDistance < prevDist ||
                (state.bestDistance == prevDist && elapsed < prevTime)
            _uiState.value = NumbersUiState.Results(
                target = state.target,
                numbers = originalNumbers,
                resultValue = state.bestValue,
                steps = state.bestSteps,
                solution = pendingSolution,
                distance = state.bestDistance,
                durationSeconds = elapsed,
                rankToday = 0,
                currentStreak = 0,
                puzzleId = "numbers_practice_${_seed.value}",
                date = "",
            )
        }
    }

    val practiceBestDistance: Int get() = UnlimitedHighScoreStore.numbersBestDistance
    val practiceBestTimeSeconds: Int get() = UnlimitedHighScoreStore.numbersBestTimeSeconds
    val practiceBestSeed: String get() = UnlimitedHighScoreStore.numbersBestSeed
    val practiceBestResultValue: Int get() = UnlimitedHighScoreStore.numbersBestResultValue
    val practiceBestSteps: List<NumbersStepDto> get() = UnlimitedHighScoreStore.numbersBestSteps

    /** Rebuilds the practice-best puzzle from its seed code. A best saved before small
     * numbers could repeat was played on the old (deck) generator, so redraw it with that. */
    fun detailForSeed(seed: String): Triple<Int, List<Int>, List<NumbersStepDto>> {
        val seedLong = UnlimitedPuzzleGenerator.seedCodeToLong(seed)
        return if (UnlimitedHighScoreStore.numbersBestGeneratorVersion >= 2) {
            UnlimitedPuzzleGenerator.generateSolvableNumbersPuzzle(seedLong)
        } else {
            UnlimitedPuzzleGenerator.generateSolvableNumbersPuzzle(seedLong, legacy = true)
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        errorMessageJob?.cancel()
    }
}
