package com.tomdunkley.dailypuzzles.ui.components

/** "1 pt", "0 pts", "12 pts". */
fun pointsText(points: Int): String = if (points == 1) "1 pt" else "$points pts"

/** "1 word", "24 words". */
fun wordsText(words: Int): String = if (words == 1) "1 word" else "$words words"
