package com.tomdunkley.dailypuzzles.ui.screens.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tomdunkley.dailypuzzles.data.network.dto.NumbersResultStatDto
import com.tomdunkley.dailypuzzles.data.network.dto.RoutesResultStatDto
import com.tomdunkley.dailypuzzles.data.network.dto.UserStatsDto
import com.tomdunkley.dailypuzzles.ui.components.AvatarIcon
import com.tomdunkley.dailypuzzles.ui.components.NumbersSolidColor
import com.tomdunkley.dailypuzzles.ui.components.RootsSolidColor
import com.tomdunkley.dailypuzzles.ui.components.SectionTopBar
import com.tomdunkley.dailypuzzles.ui.components.WordsSolidColor
import com.tomdunkley.dailypuzzles.ui.components.pointsText
import com.tomdunkley.dailypuzzles.ui.components.wordsText
import com.tomdunkley.dailypuzzles.util.formatDisplayDate
import java.time.LocalDate

@Composable
fun StatsScreen(
    onBack: () -> Unit,
    onViewScore: (puzzleId: String, userId: String) -> Unit,
    userId: String? = null,
    viewModel: StatsViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(userId) { viewModel.load(userId) }

    Scaffold(
        topBar = { SectionTopBar(title = "Stats", onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        when (val state = uiState) {
            is StatsUiState.Loading -> Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) { CircularProgressIndicator() }

            is StatsUiState.Error -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) { Text(state.message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }

            is StatsUiState.Loaded -> StatsContent(
                stats = state.stats,
                onViewScore = { puzzleId -> onViewScore(puzzleId, state.stats.userId) },
                contentPadding = padding,
            )
        }
    }
}

@Composable
private fun StatsContent(
    stats: UserStatsDto,
    onViewScore: (puzzleId: String) -> Unit,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AvatarIcon(
                stats.avatarId,
                stats.avatarColorId,
                avatarIconColor = stats.avatarIconColor,
                size = 56.dp,
            )
            Text(stats.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OverviewTile("${stats.trophiesUnlocked} / ${stats.trophiesTotal}", "Trophies", Modifier.weight(1f))
            OverviewTile(
                "${stats.challengeWins}W ${stats.challengeDraws}D ${stats.challengeLosses}L",
                "Challenge record",
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OverviewTile(fmt(stats.dailyCompleted), "Daily puzzles", Modifier.weight(1f))
            OverviewTile(fmt(stats.firstPlaces), "First places", Modifier.weight(1f))
        }

        Spacer(Modifier.height(4.dp))

        val words = stats.words
        GameStatsCard("Words", Icons.Filled.GridOn, WordsSolidColor) {
            StatRow("Completed", fmt(words.completed))
            StatRow("Longest streak", streakText(words.longestStreak))
            StatRow(
                label = "Best score",
                value = words.bestScore?.let { "${pointsText(it.score)} (${wordsText(it.wordCount)})" },
                puzzleId = words.bestScore?.puzzleId,
                onView = onViewScore,
            )
            StatRow(
                label = "Longest word",
                value = words.longestWord?.word,
                puzzleId = words.longestWord?.puzzleId,
                onView = onViewScore,
            )
            StatRow("Total words found", fmt(words.totalWords))
            StatRow("8+ letter words", fmt(words.longWords))
            StatRow("First places", fmt(words.firstPlaces), isLast = true)
        }

        val numbers = stats.numbers
        GameStatsCard("Numbers", Icons.Filled.Calculate, NumbersSolidColor) {
            StatRow("Completed", fmt(numbers.completed))
            StatRow("Longest streak", streakText(numbers.longestStreak))
            StatRow("Best score", numbers.best?.let(::numbersSummary), numbers.best?.puzzleId, onViewScore)
            StatRow("Worst score", numbers.worst?.let(::numbersSummary), numbers.worst?.puzzleId, onViewScore)
            StatRow("First places", fmt(numbers.firstPlaces), isLast = true)
        }

        val routes = stats.routes
        GameStatsCard("Routes", Icons.Filled.Route, RootsSolidColor) {
            StatRow("Completed", fmt(routes.completed))
            StatRow("Longest streak", streakText(routes.longestStreak))
            StatRow("Best time", routes.best?.let(::routesSummary), routes.best?.puzzleId, onViewScore)
            StatRow("Worst time", routes.worst?.let(::routesSummary), routes.worst?.puzzleId, onViewScore)
            StatRow("First places", fmt(routes.firstPlaces), isLast = true)
        }
    }
}

@Composable
private fun OverviewTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .border(1.5.dp, MaterialTheme.colorScheme.onSurface)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        BasicText(
            value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.titleLarge.fontSize),
        )
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GameStatsCard(
    title: String,
    icon: ImageVector,
    color: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
        }
        content()
    }
}

@Composable
private fun StatRow(
    label: String,
    value: String?,
    puzzleId: String? = null,
    onView: ((String) -> Unit)? = null,
    isLast: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(value ?: "—", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            puzzleDate(puzzleId)?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (puzzleId != null && onView != null) {
            OutlinedButton(
                onClick = { onView(puzzleId) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(32.dp),
            ) { Text("VIEW", style = MaterialTheme.typography.labelMedium) }
        }
    }
    if (!isLast) HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
}

private fun fmt(n: Int): String = "%,d".format(n)

private fun streakText(days: Int): String = if (days == 1) "1 day" else "${fmt(days)} days"

private fun puzzleDate(puzzleId: String?): String? =
    puzzleId?.substringAfter("_")?.let { runCatching { formatDisplayDate(LocalDate.parse(it)) }.getOrNull() }

private fun numbersSummary(r: NumbersResultStatDto): String =
    if (r.distance == 0) "Exact in ${durationText(r.durationSeconds)}" else "${r.resultValue} (${r.distance} away)"

private fun routesSummary(r: RoutesResultStatDto): String = durationText(r.durationSeconds)

private fun durationText(secs: Int): String {
    val m = secs / 60
    val s = secs % 60
    return if (m > 0) "${m}m ${s}s" else "${s}s"
}
