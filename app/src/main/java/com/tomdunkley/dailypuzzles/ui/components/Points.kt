package com.tomdunkley.dailypuzzles.ui.components

/** "1 pt", "0 pts", "12 pts". */
fun pointsText(points: Int): String = if (points == 1) "1 pt" else "$points pts"
