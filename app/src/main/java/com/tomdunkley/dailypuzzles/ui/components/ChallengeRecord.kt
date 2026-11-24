package com.tomdunkley.dailypuzzles.ui.components

/** "3W  1D  0L", plus "  ·  2 win streak" while the current win streak against this
 * friend in this game is at least 1. Shared so every place showing a record agrees.
 */
fun challengeRecordText(wins: Int, draws: Int, losses: Int, winStreak: Int): String {
    val record = "${wins}W  ${draws}D  ${losses}L"
    return if (winStreak > 0) "$record  ·  $winStreak win streak" else record
}
