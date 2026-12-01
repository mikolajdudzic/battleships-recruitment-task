package jd.mg.ships.rules

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * All rule parameters in one place (spec section 1).
 *
 * The configuration validates itself: [boardWidth] and [boardHeight] at least 1, non-empty [fleet],
 * every size in `1..max(boardWidth, boardHeight)`, a positive [moveTimeLimit] and a positive
 * [maxConsecutiveInvalidMoves]. A violation throws [IllegalArgumentException].
 *
 * [fleet] keeps duplicates, in the order in which sizes are passed to `placeShip`.
 */
data class RulesConfig(
    val boardWidth: Int = DEFAULT_BOARD_WIDTH,
    val boardHeight: Int = DEFAULT_BOARD_HEIGHT,
    val fleet: List<Int> = DEFAULT_FLEET,
    val moveTimeLimit: Duration = DEFAULT_MOVE_TIME_LIMIT,
    val maxConsecutiveInvalidMoves: Int = DEFAULT_MAX_CONSECUTIVE_INVALID_MOVES,
) {
    companion object {
        const val DEFAULT_BOARD_WIDTH = 10
        const val DEFAULT_BOARD_HEIGHT = 10
        val DEFAULT_FLEET: List<Int> = listOf(5, 4, 4, 3, 3, 3, 2, 2, 2, 2)
        val DEFAULT_MOVE_TIME_LIMIT: Duration = 500.milliseconds
        const val DEFAULT_MAX_CONSECUTIVE_INVALID_MOVES = 3

        val DEFAULT = RulesConfig()
    }
}
