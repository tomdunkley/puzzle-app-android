package com.tomdunkley.dailypuzzles.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserStatsDto(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("avatar_id") val avatarId: String? = null,
    @SerialName("avatar_color_id") val avatarColorId: String? = null,
    @SerialName("avatar_icon_color") val avatarIconColor: String? = null,
    @SerialName("trophies_unlocked") val trophiesUnlocked: Int,
    @SerialName("trophies_total") val trophiesTotal: Int,
    @SerialName("challenge_wins") val challengeWins: Int,
    @SerialName("challenge_draws") val challengeDraws: Int,
    @SerialName("challenge_losses") val challengeLosses: Int,
    @SerialName("daily_completed") val dailyCompleted: Int,
    @SerialName("first_places") val firstPlaces: Int,
    val words: WordsStatsDto,
    val numbers: NumbersStatsDto,
    val routes: RoutesStatsDto,
)

@Serializable
data class WordsStatsDto(
    val completed: Int,
    @SerialName("first_places") val firstPlaces: Int,
    @SerialName("best_score") val bestScore: WordsBestScoreDto? = null,
    @SerialName("longest_word") val longestWord: LongestWordDto? = null,
    @SerialName("total_words") val totalWords: Int,
    @SerialName("long_words") val longWords: Int,
    @SerialName("longest_streak") val longestStreak: Int = 0,
)

@Serializable
data class WordsBestScoreDto(
    @SerialName("puzzle_id") val puzzleId: String,
    val score: Int,
    @SerialName("word_count") val wordCount: Int,
)

@Serializable
data class LongestWordDto(
    @SerialName("puzzle_id") val puzzleId: String,
    val word: String,
)

@Serializable
data class NumbersStatsDto(
    val completed: Int,
    @SerialName("first_places") val firstPlaces: Int,
    val best: NumbersResultStatDto? = null,
    val worst: NumbersResultStatDto? = null,
    @SerialName("longest_streak") val longestStreak: Int = 0,
)

@Serializable
data class NumbersResultStatDto(
    @SerialName("puzzle_id") val puzzleId: String,
    val distance: Int,
    @SerialName("result_value") val resultValue: Int,
    @SerialName("duration_seconds") val durationSeconds: Int,
)

@Serializable
data class RoutesStatsDto(
    val completed: Int,
    @SerialName("first_places") val firstPlaces: Int,
    val best: RoutesResultStatDto? = null,
    val worst: RoutesResultStatDto? = null,
    @SerialName("longest_streak") val longestStreak: Int = 0,
)

@Serializable
data class RoutesResultStatDto(
    @SerialName("puzzle_id") val puzzleId: String,
    @SerialName("duration_seconds") val durationSeconds: Int,
)
