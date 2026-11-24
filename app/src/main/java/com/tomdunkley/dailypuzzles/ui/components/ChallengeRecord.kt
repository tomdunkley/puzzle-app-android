package com.tomdunkley.dailypuzzles.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** "3W  1D  0L", plus "  ·  streak: 2 (best: 5)" once there's ever been a win streak
 * against this friend in this game. Shared so every place showing a record agrees.
 */
fun challengeRecordText(wins: Int, draws: Int, losses: Int, winStreak: Int, bestWinStreak: Int): String {
    val record = "${wins}W  ${draws}D  ${losses}L"
    return if (bestWinStreak > 0) "$record  ·  streak: $winStreak (best: $bestWinStreak)" else record
}

fun gameSolidColor(game: String) = when (game) {
    "numbers" -> NumbersSolidColor
    "routes" -> RootsSolidColor
    else -> WordsSolidColor
}

/** Challenge results' equivalent of the daily results' streak pills. */
@Composable
fun ChallengeStreakPills(game: String, winStreak: Int, bestWinStreak: Int) {
    val tint = gameSolidColor(game)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BestScorePill(text = "$winStreak win streak", iconTint = tint, icon = Icons.Filled.LocalFireDepartment)
        if (bestWinStreak > 0) {
            BestScorePill(text = "Best: $bestWinStreak", iconTint = tint)
        }
    }
}
