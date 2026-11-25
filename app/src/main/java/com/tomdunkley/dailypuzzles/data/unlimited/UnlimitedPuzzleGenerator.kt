package com.tomdunkley.dailypuzzles.data.unlimited

import com.tomdunkley.dailypuzzles.data.network.dto.NumbersStepDto
import com.tomdunkley.dailypuzzles.data.numbers.NumbersSolver
import kotlin.random.Random

object UnlimitedPuzzleGenerator {

    private const val SEED_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private const val SEED_LENGTH = 5

    fun generateSeedCode(): String = (1..SEED_LENGTH)
        .map { SEED_CHARS[kotlin.random.Random.nextInt(SEED_CHARS.length)] }
        .joinToString("")

    fun seedCodeToLong(code: String): Long =
        code.uppercase().fold(0L) { acc, c -> acc * SEED_CHARS.length + SEED_CHARS.indexOf(c).coerceAtLeast(0) }

    // Must match BIG_BOGGLE_DICE in the backend's boggle.py so practice/challenge boards
    // have the same letter distribution as the daily puzzle.
    private val BIG_BOGGLE_DICE = listOf(
        "AAAFRS", "AAEEEE", "AAFIRS", "ADENNN", "AEEEEM",
        "AEEGMU", "AEGMNN", "AFIRSY", "BJKQXZ", "CCNSTW",
        "CEIILT", "CEILPT", "CEIPST", "DDLNOR", "DHHLOR",
        "DHHNOT", "DHLNOR", "EIIITT", "EMOTTT", "ENSSSU",
        "FIPRSY", "GORRVW", "HIPRRY", "NOOTUW", "OOOTTU",
    )

    // Pre-dice generator, kept only to redraw practice high scores saved before the board was stored.
    private const val LEGACY_LETTER_POOL =
        "AAAAAAAAABBCCDDDDEEEEEEEEEEEEFFGGGHHIIIIIIIIIJKLLLLMMNNNNNNOOOOOOOOPPQRRRRRRSSSSTTTTTTUUUUVVWWXYYZ"

    private val LARGE_NUMBERS = listOf(25, 50, 75, 100)
    // Old Countdown-style deck (at most two of each small number), kept only to redraw
    // practice bests saved before small numbers could repeat freely.
    private val LEGACY_SMALL_NUMBERS = listOf(1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10)

    fun generateBoggleBoard(seed: Long): List<String> {
        val random = Random(seed)
        return BIG_BOGGLE_DICE.shuffled(random).map { die ->
            val face = die[random.nextInt(die.length)].toString()
            if (face == "Q") "QU" else face
        }
    }

    fun generateLegacyBoggleBoard(seed: Long): List<String> {
        val random = Random(seed)
        return List(25) {
            val letter = LEGACY_LETTER_POOL[random.nextInt(LEGACY_LETTER_POOL.length)].toString()
            if (letter == "Q") "QU" else letter
        }
    }

    /** Same rules as the daily (backend numbers_game.generate_round): 0-4 distinct big
     * numbers, and small numbers 1-10 picked independently, so repeats are allowed. */
    fun generateNumbersPuzzle(seed: Long): Pair<Int, List<Int>> {
        val random = Random(seed)
        val target = random.nextInt(900) + 100
        val numLarge = random.nextInt(5)
        val selected = LARGE_NUMBERS.shuffled(random).take(numLarge) +
            List(6 - numLarge) { random.nextInt(1, 11) }
        return target to selected.sortedDescending()
    }

    private fun generateLegacyNumbersPuzzle(seed: Long): Pair<Int, List<Int>> {
        val random = Random(seed)
        val target = random.nextInt(900) + 100
        val numLarge = random.nextInt(5)
        val selected = LARGE_NUMBERS.shuffled(random).take(numLarge) +
            LEGACY_SMALL_NUMBERS.shuffled(random).take(6 - numLarge)
        return target to selected.sortedDescending()
    }

    /** A puzzle whose target can be made exactly, like the daily's: tries seed offsets
     * until one is solvable (almost always the first). Used by practice and challenges.
     * Returns (target, numbers, a solution). Does a search -- call off the main thread
     * where that matters. */
    fun generateSolvableNumbersPuzzle(seed: Long, legacy: Boolean = false): Triple<Int, List<Int>, List<NumbersStepDto>> {
        repeat(20) { attempt ->
            val s = seed + attempt * 1_000_003L
            val (target, numbers) = if (legacy) generateLegacyNumbersPuzzle(s) else generateNumbersPuzzle(s)
            val solution = NumbersSolver.solve(target, numbers)
            if (solution != null) return Triple(target, numbers, solution)
        }
        val (target, numbers) = if (legacy) generateLegacyNumbersPuzzle(seed) else generateNumbersPuzzle(seed)
        return Triple(target, numbers, emptyList())
    }
}
