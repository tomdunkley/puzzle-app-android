package com.tomdunkley.dailypuzzles.ui.screens.scoredetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import com.tomdunkley.dailypuzzles.data.network.dto.AllWordDto
import com.tomdunkley.dailypuzzles.data.network.dto.NumbersStepDto
import com.tomdunkley.dailypuzzles.util.formatDisplayDate
import com.tomdunkley.dailypuzzles.data.network.dto.ScoreDetailDto
import com.tomdunkley.dailypuzzles.ui.components.AvatarIcon
import com.tomdunkley.dailypuzzles.ui.components.BoggleBoardView
import com.tomdunkley.dailypuzzles.ui.components.NumbersSolidColor
import com.tomdunkley.dailypuzzles.ui.components.RootsSolidColor
import com.tomdunkley.dailypuzzles.ui.screens.roots.RootsPuzzle
import com.tomdunkley.dailypuzzles.ui.screens.roots.RootsGridCanvas
import com.tomdunkley.dailypuzzles.ui.components.SectionTopBar
import com.tomdunkley.dailypuzzles.ui.components.WordsSolidColor
import com.tomdunkley.dailypuzzles.ui.screens.boggle.scoreForWord
import com.tomdunkley.dailypuzzles.ui.components.numbersOpSymbol
import com.tomdunkley.dailypuzzles.ui.share.buildBoggleShareText
import com.tomdunkley.dailypuzzles.ui.share.buildNumbersShareText
import com.tomdunkley.dailypuzzles.ui.share.shareText

@Composable
fun ScoreDetailScreen(
    puzzleId: String,
    userId: String,
    isSignedIn: Boolean,
    onBack: () -> Unit,
    onSignInClick: () -> Unit,
    gameHint: String = "",
    onViewProfile: ((String) -> Unit)? = null,
    viewModel: ScoreDetailViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(puzzleId, userId) { viewModel.load(puzzleId, userId) }
    val loadedDetail = (uiState as? ScoreDetailUiState.Loaded)?.detail
    val gameLabel = when (loadedDetail?.game) {
        "numbers" -> "Numbers"
        "routes" -> "Routes"
        else -> "Words"
    }
    val dateOrSeed = loadedDetail?.let { detail ->
        if (detail.opponentName != null) {
            // Challenge result: only show seed if it's the proper 5-char format
            detail.seed?.takeIf { it.matches(Regex("[A-Z0-9]{5}")) }
        } else {
            detail.seed ?: detail.puzzleId.substringAfter("_").let { iso ->
                runCatching { formatDisplayDate(LocalDate.parse(iso)) }.getOrDefault(iso)
            }
        }
    } ?: ""
    // The date goes underneath, like a challenge's seed: "Words: 25th November 2026"
    // on one line wrapped onto two.
    val topBarTitle = if (loadedDetail != null) gameLabel else ""
    val topBarSubtitle = when {
        loadedDetail?.opponentName != null -> {
            val seedPart = if (dateOrSeed.isNotEmpty()) "$dateOrSeed  ·  " else ""
            "${seedPart}vs ${loadedDetail.opponentName}"
        }
        loadedDetail != null && dateOrSeed.isNotEmpty() -> dateOrSeed
        else -> null
    }
    val effectiveGame = gameHint.ifEmpty {
        when {
            puzzleId.startsWith("boggle") -> "boggle"
            puzzleId.startsWith("numbers") -> "numbers"
            puzzleId.startsWith("routes") -> "routes"
            else -> null
        }
    } ?: loadedDetail?.game
    val topBarColor = when (effectiveGame) {
        "numbers" -> NumbersSolidColor.copy(alpha = 0.15f)
        "routes" -> RootsSolidColor.copy(alpha = 0.15f)
        else -> WordsSolidColor.copy(alpha = 0.15f)
    }

    Scaffold(
        topBar = {
            SectionTopBar(
                title = topBarTitle,
                subtitle = topBarSubtitle,
                backgroundColor = topBarColor,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val detail = loadedDetail
                    if (detail?.opponentAvatarId != null) {
                        AvatarIcon(
                            avatarId = detail.opponentAvatarId,
                            avatarColorId = detail.opponentAvatarColorId,
                            avatarIconColor = detail.opponentAvatarIconColor,
                            size = 32.dp,
                        )
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        ScoreDetailBody(
            viewModel = viewModel,
            userId = userId,
            isSignedIn = isSignedIn,
            onSignInClick = onSignInClick,
            onViewProfile = onViewProfile,
            modifier = Modifier.padding(padding),
        )
    }
}

/** A player whose found words get their avatar shown in the all-words list. */
internal data class WordFinder(
    val avatarId: String?,
    val avatarColorId: String?,
    val avatarIconColor: String?,
    val words: Set<String>,
)

internal fun ScoreDetailDto.toWordFinder() = WordFinder(
    avatarId = avatarId,
    avatarColorId = avatarColorId,
    avatarIconColor = avatarIconColor,
    words = validWords.orEmpty().map { it.uppercase() }.toSet(),
)

@Composable
internal fun ScoreDetailBody(
    viewModel: ScoreDetailViewModel,
    userId: String,
    isSignedIn: Boolean,
    onSignInClick: () -> Unit,
    onViewProfile: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    wordFinders: List<WordFinder>? = null,
) {
    val uiState by viewModel.uiState.collectAsState()
    val allWordsState by viewModel.allWordsState.collectAsState()
    val context = LocalContext.current
    var showAllWordsDialog by remember { mutableStateOf(false) }
    var showSolutionDialog by remember { mutableStateOf(false) }

    when (val state = uiState) {
        is ScoreDetailUiState.Loading -> CenteredContent(modifier) {
            CircularProgressIndicator()
        }
        is ScoreDetailUiState.Error -> CenteredContent(modifier) {
            Text(state.message, style = MaterialTheme.typography.bodyLarge)
        }
        is ScoreDetailUiState.Loaded -> Column(
            modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val isNumbers = state.detail.game == "numbers"
            val isRoutes = state.detail.game == "routes"
            if (isSignedIn && (isNumbers || isRoutes || state.detail.locked)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (onViewProfile != null)
                                Modifier.clickable { onViewProfile(userId) }
                            else Modifier,
                        )
                        .padding(top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarIcon(state.detail.avatarId, state.detail.avatarColorId, avatarIconColor = state.detail.avatarIconColor, size = 40.dp)
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(state.detail.displayName, style = MaterialTheme.typography.titleLarge)
                        if (state.detail.rankToday > 0) {
                            Text(
                                "Global rank ${if (state.detail.rankTodayIsTied) "=" else "#"}${state.detail.rankToday} today",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            val centeredLayout = isNumbers || isRoutes || state.detail.locked
            Column(
                modifier = if (centeredLayout) {
                    Modifier.weight(1f).padding(vertical = 12.dp)
                } else {
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (centeredLayout) {
                    Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                } else {
                    Arrangement.spacedBy(12.dp)
                },
            ) {
                when {
                    isNumbers -> NumbersDetailContent(state.detail, isOwnScore = state.isOwnScore)
                    isRoutes -> RoutesDetailContent(state.detail, state.routesPuzzle)
                    else -> BoggleDetailContent(
                        state.detail,
                        isSignedIn,
                        onViewProfile = onViewProfile,
                    )
                }
            }

            if (state.detail.game == "boggle" && !state.detail.locked) {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
                    onClick = {
                        viewModel.loadAllWords(state.detail.puzzleId)
                        showAllWordsDialog = true
                    },
                ) {
                    Text("VIEW ALL POSSIBLE WORDS")
                }
            }
            // Shown whenever there's a solution to show -- including when the target is
            // one of the starting numbers (empty steps), which the dialog explains.
            if (isNumbers && !state.detail.locked && state.detail.solutionSteps != null) {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
                    onClick = { showSolutionDialog = true },
                ) {
                    Text("VIEW SOLUTION")
                }
            }
            val isChallenge = state.detail.puzzleId.startsWith("ch_")
            if (state.isOwnScore && !isRoutes && !isChallenge) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface,
                        contentColor = MaterialTheme.colorScheme.surface,
                    ),
                    onClick = {
                        val date = state.detail.puzzleId.substringAfter("_")
                        val text = if (isNumbers) {
                            buildNumbersShareText(
                                date = date,
                                target = state.detail.target ?: 0,
                                resultValue = state.detail.resultValue ?: 0,
                                distance = state.detail.distance ?: 0,
                                durationSeconds = state.detail.durationSeconds ?: 0,
                                rankToday = if (isSignedIn && state.detail.rankToday > 0) state.detail.rankToday else null,
                            )
                        } else {
                            buildBoggleShareText(
                                date = date,
                                score = state.detail.score ?: 0,
                                wordCount = state.detail.validWords?.size ?: 0,
                                rankToday = if (isSignedIn && state.detail.rankToday > 0) state.detail.rankToday else null,
                            )
                        }
                        shareText(context, text)
                    },
                ) {
                    Text("SHARE")
                }
            }
            if (!isSignedIn) {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
                    onClick = onSignInClick,
                ) {
                    Text("SIGN IN TO SAVE")
                }
            }
            Spacer(modifier = Modifier.height(4.dp))

            if (showAllWordsDialog) {
                AllWordsDialog(
                    state = allWordsState,
                    finders = wordFinders ?: listOf(state.detail.toWordFinder()),
                    onClose = { showAllWordsDialog = false },
                )
            }
            if (showSolutionDialog) {
                SolutionDialog(
                    steps = state.detail.solutionSteps ?: emptyList(),
                    target = state.detail.target ?: 0,
                    solutionValue = state.detail.solutionValue ?: state.detail.target ?: 0,
                    onClose = { showSolutionDialog = false },
                )
            }
        }
    }
}

@Composable
private fun AllWordsDialog(state: AllWordsState, finders: List<WordFinder>, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("All possible words", style = MaterialTheme.typography.titleLarge)
                when (state) {
                    AllWordsState.Idle, AllWordsState.Loading -> Box(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                    is AllWordsState.Error -> Text(
                        state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    is AllWordsState.Loaded -> FlowRow(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.words.forEach { entry ->
                            val foundBy = finders.filter { entry.word.uppercase() in it.words }
                            Row(
                                modifier = Modifier
                                    .background(
                                        if (foundBy.isNotEmpty()) WordsSolidColor.copy(alpha = 0.25f)
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                foundBy.forEach { finder ->
                                    AvatarIcon(
                                        finder.avatarId,
                                        finder.avatarColorId,
                                        avatarIconColor = finder.avatarIconColor,
                                        size = 14.dp,
                                    )
                                }
                                Text(
                                    text = "${entry.word} (${entry.score})",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
                    onClick = onClose,
                ) {
                    Text("CLOSE")
                }
            }
        }
    }
}

@Composable
private fun SolutionDialog(steps: List<NumbersStepDto>, target: Int, solutionValue: Int, onClose: () -> Unit) {
    val exact = solutionValue == target
    Dialog(onDismissRequest = onClose) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (exact) "ONE WAY TO $target" else "CLOSEST TO $target",
                    style = MaterialTheme.typography.titleLarge,
                )
                if (!exact) {
                    val away = kotlin.math.abs(target - solutionValue)
                    Text(
                        "$target can't be made exactly. The closest possible is $solutionValue ($away away).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                if (steps.isEmpty()) {
                    Text(
                        "No working needed — $solutionValue is one of the starting numbers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        steps.forEach { step ->
                            Text(
                                "${step.a} ${numbersOpSymbol(step.op)} ${step.b} = ${step.result}",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
                    onClick = onClose,
                ) { Text("CLOSE") }
            }
        }
    }
}

@Composable
private fun ColumnScope.RoutesDetailContent(detail: ScoreDetailDto, routesPuzzle: RootsPuzzle?) {
    val secs = detail.durationSeconds ?: 0
    val m = secs / 60
    val s = secs % 60
    val timeStr = if (m > 0) "${m}m ${s}s" else "${s}s"
    Text(
        text = "Solved in $timeStr!",
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    if (detail.locked) {
        LockedNotice("Complete today's Routes puzzle to see the board.")
        return
    }
    if (routesPuzzle != null) {
        RootsGridCanvas(
            n = routesPuzzle.gridSize,
            startCell = routesPuzzle.startCell,
            endCell = routesPuzzle.endCell,
            rowClues = routesPuzzle.rowClues,
            colClues = routesPuzzle.colClues,
            path = routesPuzzle.solution,
            crossMarkers = emptySet(),
            tickMarkers = emptySet(),
            interactive = false,
            onDragStart = {},
            onCellDrag = {},
            onTapCell = {},
            modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(1f),
        )
    }
}

@Composable
private fun ColumnScope.BoggleDetailContent(
    detail: ScoreDetailDto,
    isSignedIn: Boolean,
    onViewProfile: ((String) -> Unit)? = null,
) {
    if (detail.locked) {
        Text(
            text = "Score: ${detail.score ?: 0}",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        LockedNotice("Complete today's Words puzzle to see the board and word list.")
        return
    }

    if (isSignedIn) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                modifier = Modifier
                    .then(if (onViewProfile != null) Modifier.clickable { onViewProfile(detail.userId) } else Modifier)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarIcon(detail.avatarId, detail.avatarColorId, avatarIconColor = detail.avatarIconColor, size = 40.dp)
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(detail.displayName, style = MaterialTheme.typography.titleLarge)
                    if (detail.rankToday > 0) {
                        Text(
                            "Global rank ${if (detail.rankTodayIsTied) "=" else "#"}${detail.rankToday} today",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Score: ${detail.score ?: 0}", style = MaterialTheme.typography.titleLarge)
                val wordCount = detail.validWords?.size ?: 0
                Text(
                    "$wordCount word${if (wordCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        Text("Score: ${detail.score ?: 0}", style = MaterialTheme.typography.titleLarge)
        val wordCount = detail.validWords?.size ?: 0
        Text(
            "$wordCount word${if (wordCount == 1) "" else "s"}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    BoggleBoardView(board = detail.board ?: emptyList())

    val words = (detail.validWords ?: emptyList()).sortedByDescending { it.length }
    if (words.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            words.forEach { word ->
                Text(
                    text = "$word (${scoreForWord(word)})",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    } else {
        Text(
            "No words found.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ColumnScope.NumbersDetailContent(detail: ScoreDetailDto, isOwnScore: Boolean) {
    val distance = detail.distance ?: 0
    Text(
        text = if (distance == 0) {
            "Got it in ${detail.durationSeconds ?: 0}s!"
        } else {
            "Reached ${detail.resultValue ?: 0} ($distance away)"
        },
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )

    if (detail.locked) {
        LockedNotice("Complete today's Numbers puzzle to see the target, numbers, and method.")
        return
    }

    Text("Target: ${detail.target ?: 0}", style = MaterialTheme.typography.titleLarge)
    Text(
        (detail.numbers ?: emptyList()).joinToString(", "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val steps = detail.steps ?: emptyList()
    if (steps.isNotEmpty()) {
        Text(
            if (isOwnScore) "How you got there:" else "How they got there:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            steps.forEach { step ->
                Text(
                    "${step.a} ${numbersOpSymbol(step.op)} ${step.b} = ${step.result}",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun LockedNotice(message: String) {
    Text(
        message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CenteredContent(modifier: Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        content = content,
    )
}
