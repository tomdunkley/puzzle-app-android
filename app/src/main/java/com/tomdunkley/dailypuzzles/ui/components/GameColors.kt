package com.tomdunkley.dailypuzzles.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Solid brand colors for each game, used on home card left strips. */
val WordsSolidColor = Color(0xFFE65100)     // deep orange 900
val NumbersSolidColor = Color(0xFF1976D2)   // blue 700

/** Medium-soft tints used as icon colors on white backgrounds. */
val WordsIconColor = Color(0xFFFFCC80)      // orange 200
val NumbersIconColor = Color(0xFF64B5F6)    // blue 300

/** Very pale tints used for leaderboard headers and game-screen top bars. */
val WordsAccentColor = Color(0xFFFFF3E0)    // orange 50
val NumbersAccentColor = Color(0xFFE3F2FD)  // blue 50

val RootsSolidColor = Color(0xFF2E7D32)     // green 800
val RootsIconColor = Color(0xFF81C784)      // green 300
val RootsAccentColor = Color(0xFFE8F5E9)    // green 50

/** True when the app is drawing its dark colour scheme (follows the system setting). */
@Composable
fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** "Correct" / "done" green: green 800 on light backgrounds, a lighter green 400 in dark
 * mode so it stays readable on near-black. */
@Composable
fun successGreen(): Color = if (isDarkTheme()) Color(0xFF66BB6A) else Color(0xFF2E7D32)
