package com.tomdunkley.dailypuzzles.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** "3W  1D  0L", followed by
 *  - "  ·  streak: 2 (best: 5)" while on a win streak,
 *  - "  ·  best streak: 5" when not, but there has been one,
 *  - nothing if there's never been a win against this friend in this game.
 * Shared so every place showing a record agrees.
 */
fun challengeRecordText(wins: Int, draws: Int, losses: Int, winStreak: Int, bestWinStreak: Int): String {
    val record = "${wins}W  ${draws}D  ${losses}L"
    return when {
        winStreak > 0 -> "$record  ·  streak: $winStreak (best: $bestWinStreak)"
        bestWinStreak > 0 -> "$record  ·  best streak: $bestWinStreak"
        else -> record
    }
}

fun gameSolidColor(game: String) = when (game) {
    "numbers" -> NumbersSolidColor
    "routes" -> RootsSolidColor
    else -> WordsSolidColor
}

/** Challenge results' equivalent of the daily results' streak pills (with 12dp of
 * space above them). Shows nothing at all unless there's a current win streak. */
@Composable
fun ChallengeStreakPills(game: String, winStreak: Int, bestWinStreak: Int) {
    if (winStreak <= 0) return
    val tint = gameSolidColor(game)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BestScorePill(text = "$winStreak win streak", iconTint = tint, icon = Icons.Filled.LocalFireDepartment)
        BestScorePill(text = "Best: $bestWinStreak", iconTint = tint)
    }
}
