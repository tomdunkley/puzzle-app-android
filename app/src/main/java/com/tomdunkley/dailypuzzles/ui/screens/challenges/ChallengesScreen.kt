package com.tomdunkley.dailypuzzles.ui.screens.challenges

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tomdunkley.dailypuzzles.data.challenges.CompletedChallengesStore
import com.tomdunkley.dailypuzzles.data.challenges.InProgressChallengeStore
import com.tomdunkley.dailypuzzles.data.network.dto.ChallengeSummaryGameDto
import com.tomdunkley.dailypuzzles.data.network.dto.FriendSummaryDto
import com.tomdunkley.dailypuzzles.ui.components.AvatarIcon
import com.tomdunkley.dailypuzzles.ui.components.ChallengeStreakPills
import com.tomdunkley.dailypuzzles.ui.components.NumbersSolidColor
import com.tomdunkley.dailypuzzles.ui.components.RootsSolidColor
import com.tomdunkley.dailypuzzles.ui.components.SectionTopBar
import com.tomdunkley.dailypuzzles.ui.components.WordsSolidColor
import com.tomdunkley.dailypuzzles.ui.components.challengeRecordText

private fun gameColor(game: String) = when (game) {
    "boggle" -> WordsSolidColor
    "numbers" -> NumbersSolidColor
    else -> RootsSolidColor
}

private fun gameIcon(game: String) = when (game) {
    "boggle" -> Icons.Filled.GridOn
    "numbers" -> Icons.Filled.Calculate
    else -> Icons.Filled.Route
}

private fun gameName(game: String) = when (game) {
    "boggle" -> "Words"
    "numbers" -> "Numbers"
    else -> "Routes"
}

@Composable
fun ChallengesScreen(
    onBack: () -> Unit,
    onGoToChallenge: (friendId: String) -> Unit,
    onViewScore: (challengeId: String, userId: String, game: String) -> Unit = { _, _, _ -> },
    onViewChallenge: (challengeId: String, myUserId: String, game: String) -> Unit = { _, _, _ -> },
    onStartGame: (game: String) -> Unit = {},
    viewModel: ChallengesViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val navEvent by viewModel.navEvent.collectAsState()
    var showFriendPicker by remember { mutableStateOf(false) }
    var myTurnExpanded by viewModel::myTurnExpanded
    var waitingExpanded by viewModel::waitingExpanded
    var previousExpanded by viewModel::previousExpanded
    val expandedCards = viewModel.expandedCards

    // Result queue: unseen completed challenges to show one by one
    var resultQueueIndex by remember { mutableStateOf(0) }
    val resultQueue by remember {
        derivedStateOf {
            val loaded = uiState as? ChallengesUiState.Loaded ?: return@derivedStateOf emptyList()
            loaded.challengeData.flatMap { fcd ->
                fcd.games.mapNotNull { game ->
                    val id = game.lastChallengeId ?: return@mapNotNull null
                    if (CompletedChallengesStore.isUnseen(id)) Pair(fcd, game) else null
                }
            }
        }
    }
    val currentResultItem = if (resultQueueIndex < resultQueue.size) resultQueue[resultQueueIndex] else null
    // Mark as seen when a result card is displayed
    currentResultItem?.second?.lastChallengeId?.let { id ->
        LaunchedEffect(id) { CompletedChallengesStore.markSeen(id) }
    }

    val wrappedOnViewScore: (String, String, String) -> Unit = { challengeId, userId, game ->
        CompletedChallengesStore.markSeen(challengeId)
        onViewScore(challengeId, userId, game)
    }
    val myUserIdForView = (uiState as? ChallengesUiState.Loaded)?.myUserId.orEmpty()
    val wrappedOnViewChallenge: (String, String) -> Unit = { challengeId, game ->
        CompletedChallengesStore.markSeen(challengeId)
        onViewChallenge(challengeId, myUserIdForView, game)
    }

    val inProgressId = remember { InProgressChallengeStore.getInProgressChallengeId() }

    LaunchedEffect(Unit) { viewModel.load() }

    LaunchedEffect(navEvent) {
        val event = navEvent as? ChallengesNavEvent.StartGame ?: return@LaunchedEffect
        viewModel.clearNavEvent()
        onStartGame(event.game)
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = { SectionTopBar(title = "Challenges", onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        when (val state = uiState) {
            is ChallengesUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            is ChallengesUiState.Error -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) { Text(state.message, style = MaterialTheme.typography.bodyLarge) }

            is ChallengesUiState.Loaded -> {
                val allPairs: List<Pair<FriendChallengeData, ChallengeSummaryGameDto>> =
                    state.challengeData.flatMap { fcd -> fcd.games.map { fcd to it } }

                fun List<Pair<FriendChallengeData, ChallengeSummaryGameDto>>.byRecent() =
                    sortedByDescending { (_, g) -> g.updatedAtEpoch ?: g.expiresAtEpoch ?: 0L }

                val myTurn = allPairs.filter { (_, g) -> g.status == "open" }.byRecent()
                val waiting = allPairs.filter { (_, g) -> g.status == "waiting" }.byRecent()
                val previous = allPairs.filter { (_, g) ->
                    g.status == null && g.lastChallengeId != null
                }.byRecent()

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Button(
                            onClick = { showFriendPicker = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onSurface,
                                contentColor = MaterialTheme.colorScheme.surface,
                            ),
                        ) { Text("CREATE CHALLENGE") }
                    }

                    if (myTurn.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            CollapsibleSectionHeader("Your Turn", myTurnExpanded) { myTurnExpanded = !myTurnExpanded }
                        }
                        item {
                            AnimatedVisibility(
                                visible = myTurnExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    myTurn.forEach { (fcd, game) ->
                                        val cardKey = "open_${fcd.friend.userId}_${game.game}"
                                        val isResumable = game.challengeId != null && game.challengeId == inProgressId
                                        FriendGameCard(
                                            friend = fcd.friend,
                                            game = game,
                                            myUserId = state.myUserId,
                                            isExpanded = expandedCards[cardKey] == true,
                                            onToggle = { expandedCards[cardKey] = expandedCards[cardKey] != true },
                                            actionLabel = if (isResumable) "RESUME" else null,
                                            onAction = {
                                                if (isResumable) {
                                                    viewModel.resumeChallenge(game.game)
                                                } else {
                                                    val pd = game.puzzleData
                                                    val id = game.challengeId
                                                    if (pd != null && id != null) {
                                                        viewModel.playExistingChallenge(game.game, id, pd, fcd.friend)
                                                    } else {
                                                        onGoToChallenge(fcd.friend.userId)
                                                    }
                                                }
                                            },
                                            onViewScore = wrappedOnViewScore,
                                            onViewChallenge = wrappedOnViewChallenge,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (waiting.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            CollapsibleSectionHeader("Waiting", waitingExpanded) { waitingExpanded = !waitingExpanded }
                        }
                        item {
                            AnimatedVisibility(
                                visible = waitingExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    waiting.forEach { (fcd, game) ->
                                        val cardKey = "waiting_${fcd.friend.userId}_${game.game}"
                                        FriendGameCard(
                                            friend = fcd.friend,
                                            game = game,
                                            myUserId = state.myUserId,
                                            isExpanded = expandedCards[cardKey] == true,
                                            onToggle = { expandedCards[cardKey] = expandedCards[cardKey] != true },
                                            onAction = { onGoToChallenge(fcd.friend.userId) },
                                            onViewScore = wrappedOnViewScore,
                                            onViewChallenge = wrappedOnViewChallenge,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (myTurn.isEmpty() && waiting.isEmpty() && previous.isEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "No active challenges.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    if (previous.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            CollapsibleSectionHeader("Previous", previousExpanded) { previousExpanded = !previousExpanded }
                        }
                        item {
                            AnimatedVisibility(
                                visible = previousExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    previous.forEach { (fcd, game) ->
                                        val cardKey = "prev_${fcd.friend.userId}_${game.game}"
                                        FriendGameCard(
                                            friend = fcd.friend,
                                            game = game,
                                            myUserId = state.myUserId,
                                            isExpanded = expandedCards[cardKey] == true,
                                            onToggle = { expandedCards[cardKey] = expandedCards[cardKey] != true },
                                            onAction = { viewModel.createRematch(fcd.friend, game.game) },
                                            onViewScore = wrappedOnViewScore,
                                            onViewChallenge = wrappedOnViewChallenge,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showFriendPicker) {
                    FriendPickerDialog(
                        friends = state.friends,
                        onDismiss = { showFriendPicker = false },
                        onSelectFriend = { friendId ->
                            showFriendPicker = false
                            onGoToChallenge(friendId)
                        },
                    )
                }

            }
        }
    }

    // Full-screen result overlay — shown on top of the Scaffold
    val loadedState = uiState as? ChallengesUiState.Loaded
    AnimatedVisibility(
        visible = currentResultItem != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        if (currentResultItem != null && loadedState != null) {
            val (fcd, game) = currentResultItem
            ResultQueueScreen(
                friend = fcd.friend,
                game = game,
                myDisplayName = loadedState.myDisplayName,
                myAvatarId = loadedState.myAvatarId,
                myAvatarColorId = loadedState.myAvatarColorId,
                myAvatarIconColor = loadedState.myAvatarIconColor,
                onViewResults = { wrappedOnViewChallenge(game.lastChallengeId!!, game.game) },
                onContinue = { resultQueueIndex++ },
            )
        }
    }
    } // end outer Box
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 2.dp),
    )
}

@Composable
private fun CollapsibleSectionHeader(text: String, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onToggle,
            )
            .padding(bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ColumnScope.PreviousChallengeContent(
    game: ChallengeSummaryGameDto,
    onViewChallenge: (challengeId: String, gameId: String) -> Unit,
) {
    val lastResult = game.lastResult
    val outcomeText = when (lastResult?.outcome) {
        "win" -> "You won the last challenge"
        "loss" -> "You lost the last challenge"
        "draw" -> "Last challenge was a draw"
        else -> "Last challenge"
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                outcomeText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (lastResult != null) {
                Text(
                    "${lastResult.mySummary} vs ${lastResult.theirSummary}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(
                challengeRecordText(game.recordWins, game.recordDraws, game.recordLosses, game.recordWinStreak, game.recordBestWinStreak),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedButton(onClick = { onViewChallenge(game.lastChallengeId!!, game.game) }) { Text("VIEW") }
        }
    }
}

private val BlackButtonColors @Composable get() = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.onSurface,
    contentColor = MaterialTheme.colorScheme.surface,
)

@Composable
private fun FriendGameCard(
    friend: FriendSummaryDto,
    game: ChallengeSummaryGameDto,
    myUserId: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onAction: () -> Unit,
    onViewScore: (challengeId: String, userId: String, gameId: String) -> Unit,
    onViewChallenge: (challengeId: String, gameId: String) -> Unit,
    actionLabel: String? = null,
) {
    val color = gameColor(game.game)
    val lastResult = game.lastResult

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.08f))
            .padding(12.dp),
    ) {
        // Header row: chevron+avatar+name (left), game icon+name (right) — clickable to expand/collapse
        Row(
            modifier = Modifier.fillMaxWidth().clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onToggle,
            ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp),
                )
                AvatarIcon(
                    friend.avatarId, friend.avatarColorId,
                    avatarIconColor = friend.avatarIconColor, size = 32.dp,
                )
                Text(
                    friend.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(gameIcon(game.game), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Text(
                    gameName(game.game),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = color,
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            when (game.status) {
            "waiting" -> {
                // Active challenge info — exactly as on the friend challenge page
                Text(
                    "Waiting for ${friend.displayName}...",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (game.expiresAtEpoch != null) {
                    val nowEpoch = System.currentTimeMillis() / 1000
                    val daysLeft = ((game.expiresAtEpoch - nowEpoch) / (24 * 3600)).coerceAtLeast(0)
                    val expiryText = when {
                        daysLeft == 0L -> "Challenge expires today"
                        daysLeft == 1L -> "Challenge expires in 1 day"
                        else -> "Challenge expires in $daysLeft days"
                    }
                    Text(
                        expiryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (game.challengeId != null) {
                    Button(
                        onClick = { onViewScore(game.challengeId, myUserId, game.game) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = BlackButtonColors,
                    ) { Text("VIEW YOUR BOARD") }
                }
                // Previous challenge below a divider
                if (game.lastChallengeId != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                    PreviousChallengeContent(game, onViewChallenge)
                }
            }
            "open" -> {
                val hasData = game.puzzleData != null
                Text(
                    when {
                        game.createdByMe -> "You started this challenge"
                        hasData -> "${friend.displayName} has challenged you"
                        else -> "There is an open challenge"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (game.expiresAtEpoch != null) {
                    val nowEpoch = System.currentTimeMillis() / 1000
                    val daysLeft = ((game.expiresAtEpoch - nowEpoch) / (24 * 3600)).coerceAtLeast(0)
                    val expiryText = when {
                        daysLeft == 0L -> "Challenge expires today"
                        daysLeft == 1L -> "Challenge expires in 1 day"
                        else -> "Challenge expires in $daysLeft days"
                    }
                    Text(
                        expiryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Button(
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth(),
                    colors = BlackButtonColors,
                ) { Text(actionLabel ?: if (hasData && !game.createdByMe) "RESPOND TO CHALLENGE" else "PLAY") }
                if (game.lastChallengeId != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                    PreviousChallengeContent(game, onViewChallenge)
                }
            }
            else -> {
                // null = previous challenge
                val statusText = when (lastResult?.outcome) {
                    "win" -> "You won the last challenge"
                    "loss" -> "You lost the last challenge"
                    "draw" -> "Last challenge was a draw"
                    else -> if (game.lastChallengeId != null) "Last challenge" else null
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (statusText != null) {
                            Text(
                                statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (lastResult != null) {
                            Text(
                                "${lastResult.mySummary} vs ${lastResult.theirSummary}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            challengeRecordText(game.recordWins, game.recordDraws, game.recordLosses, game.recordWinStreak, game.recordBestWinStreak),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (game.lastChallengeId != null) {
                            OutlinedButton(onClick = { onViewChallenge(game.lastChallengeId, game.game) }) { Text("VIEW") }
                        }
                    }
                }
            }
        }

        // REMATCH spans the full width at the bottom
        if (game.status == null) {
            Button(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth(),
                colors = BlackButtonColors,
            ) { Text("REMATCH") }
        }
            } // end when (closes inner Column)
        } // end AnimatedVisibility (closes outer Column)
    }
}

@Composable
private fun ResultQueueScreen(
    friend: FriendSummaryDto,
    game: ChallengeSummaryGameDto,
    myDisplayName: String,
    myAvatarId: String?,
    myAvatarColorId: String?,
    myAvatarIconColor: String?,
    onViewResults: () -> Unit,
    onContinue: () -> Unit,
) {
    val lastResult = game.lastResult
    val outcomeText = when (lastResult?.outcome) {
        "win" -> "You won!"
        "loss" -> "You lost"
        "draw" -> "It's a draw"
        else -> "Challenge complete"
    }
    Scaffold(
        topBar = { SectionTopBar(title = gameName(game.game), onBack = onContinue) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = outcomeText,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            ChallengeStreakPills(game.game, game.recordWinStreak, game.recordBestWinStreak)
            Spacer(Modifier.height(16.dp))
            if (lastResult != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AvatarIcon(myAvatarId, myAvatarColorId, avatarIconColor = myAvatarIconColor, size = 40.dp)
                        Text(myDisplayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(lastResult.mySummary, style = MaterialTheme.typography.titleMedium)
                    }
                    Text("vs", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AvatarIcon(friend.avatarId, friend.avatarColorId, avatarIconColor = friend.avatarIconColor, size = 40.dp)
                        Text(friend.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(lastResult.theirSummary, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            if (game.lastChallengeId != null) {
                OutlinedButton(
                    onClick = onViewResults,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
                ) { Text("VIEW RESULTS") }
                Spacer(Modifier.height(8.dp))
            }
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface,
                ),
            ) { Text("BACK TO CHALLENGES") }
        }
    }
}

@Composable
private fun FriendPickerDialog(
    friends: List<FriendSummaryDto>,
    onDismiss: () -> Unit,
    onSelectFriend: (String) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Challenge a friend", style = MaterialTheme.typography.titleLarge)
                if (friends.isEmpty()) {
                    Text(
                        "No friends yet. Add some from your profile.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        friends.forEachIndexed { index, friend ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AvatarIcon(
                                    friend.avatarId, friend.avatarColorId,
                                    avatarIconColor = friend.avatarIconColor, size = 36.dp,
                                )
                                Text(
                                    friend.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { onSelectFriend(friend.userId) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.onSurface,
                                        contentColor = MaterialTheme.colorScheme.surface,
                                    ),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                ) { Text("CHALLENGE") }
                            }
                        }
                    }
                }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
                    onClick = onDismiss,
                ) { Text("CANCEL") }
            }
        }
    }
}
