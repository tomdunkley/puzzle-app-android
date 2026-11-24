package com.tomdunkley.dailypuzzles.ui.screens.scoredetail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tomdunkley.dailypuzzles.ui.components.AvatarIcon
import com.tomdunkley.dailypuzzles.ui.components.NumbersSolidColor
import com.tomdunkley.dailypuzzles.ui.components.RootsSolidColor
import com.tomdunkley.dailypuzzles.ui.components.SectionTopBar
import com.tomdunkley.dailypuzzles.ui.components.WordsSolidColor

@Composable
fun ChallengeResultScreen(
    challengeId: String,
    myUserId: String,
    game: String,
    isSignedIn: Boolean,
    onBack: () -> Unit,
    onSignInClick: () -> Unit,
    onViewProfile: ((String) -> Unit)? = null,
) {
    val myViewModel: ScoreDetailViewModel = viewModel(key = "challenge_${challengeId}_me")
    val theirViewModel: ScoreDetailViewModel = viewModel(key = "challenge_${challengeId}_them")
    val myState by myViewModel.uiState.collectAsState()
    val theirState by theirViewModel.uiState.collectAsState()

    LaunchedEffect(challengeId, myUserId) { myViewModel.load(challengeId, myUserId) }
    val myDetail = (myState as? ScoreDetailUiState.Loaded)?.detail
    val theirDetail = (theirState as? ScoreDetailUiState.Loaded)?.detail
    val opponentUserId = myDetail?.opponentUserId
    LaunchedEffect(opponentUserId) {
        if (opponentUserId != null) theirViewModel.load(challengeId, opponentUserId)
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val effectiveGame = game.ifEmpty { myDetail?.game.orEmpty() }
    val gameColor = when (effectiveGame) {
        "numbers" -> NumbersSolidColor
        "routes" -> RootsSolidColor
        else -> WordsSolidColor
    }
    val gameLabel = when (effectiveGame) {
        "numbers" -> "Numbers"
        "routes" -> "Routes"
        else -> "Words"
    }
    val seed = myDetail?.seed?.takeIf { it.matches(Regex("[A-Z0-9]{5}")) }
    val opponentName = myDetail?.opponentName ?: "Opponent"
    // Until the results have loaded there's nothing real to show, so no placeholder
    // tabs/avatars/"vs Opponent" -- just the title and a spinner.
    val subtitle = listOfNotNull(seed, myDetail?.opponentName?.let { "vs $it" })
        .joinToString("  ·  ")
        .ifEmpty { null }

    Scaffold(
        topBar = {
            SectionTopBar(
                title = gameLabel,
                subtitle = subtitle,
                backgroundColor = gameColor.copy(alpha = 0.15f),
                onBack = onBack,
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        val loadState = myState
        // Also wait for the opponent's side (when there is one), so the word-finder
        // markers in the lists don't pop in after the page has appeared.
        val opponentPending = opponentUserId != null && theirState is ScoreDetailUiState.Loading
        if (loadState !is ScoreDetailUiState.Loaded || opponentPending) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (loadState is ScoreDetailUiState.Error) {
                    Text(
                        loadState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    CircularProgressIndicator()
                }
            }
            return@Scaffold
        }
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                ResultTab(
                    label = "You",
                    avatarId = myDetail?.avatarId,
                    avatarColorId = myDetail?.avatarColorId,
                    avatarIconColor = myDetail?.avatarIconColor,
                    selected = selectedTab == 0,
                    color = gameColor,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f),
                )
                ResultTab(
                    label = opponentName,
                    avatarId = theirDetail?.avatarId ?: myDetail?.opponentAvatarId,
                    avatarColorId = theirDetail?.avatarColorId ?: myDetail?.opponentAvatarColorId,
                    avatarIconColor = theirDetail?.avatarIconColor ?: myDetail?.opponentAvatarIconColor,
                    selected = selectedTab == 1,
                    color = gameColor,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
            key(selectedTab) {
                ScoreDetailBody(
                    viewModel = if (selectedTab == 0) myViewModel else theirViewModel,
                    userId = if (selectedTab == 0) myUserId else opponentUserId.orEmpty(),
                    isSignedIn = isSignedIn,
                    onSignInClick = onSignInClick,
                    onViewProfile = onViewProfile,
                    modifier = Modifier.weight(1f),
                    wordFinders = listOfNotNull(myDetail, theirDetail).map { it.toWordFinder() },
                )
            }
        }
    }
}

@Composable
private fun ResultTab(
    label: String,
    avatarId: String?,
    avatarColorId: String?,
    avatarIconColor: String?,
    selected: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(if (selected) color.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AvatarIcon(avatarId, avatarColorId, avatarIconColor = avatarIconColor, size = 24.dp)
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (selected) color else Color.Transparent),
        )
    }
}
