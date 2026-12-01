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
 * Validation happens once, in the constructor, so the caller must not mutate the list it passes as [fleet].
 */
data class RulesConfig(
    val boardWidth: Int = DEFAULT_BOARD_WIDTH,
    val boardHeight: Int = DEFAULT_BOARD_HEIGHT,
    val fleet: List<Int> = DEFAULT_FLEET,
    val moveTimeLimit: Duration = DEFAULT_MOVE_TIME_LIMIT,
    val maxConsecutiveInvalidMoves: Int = DEFAULT_MAX_CONSECUTIVE_INVALID_MOVES,
) {
    init {
        require(boardWidth >= 1) { "boardWidth must be at least 1, was $boardWidth" }
        require(boardHeight >= 1) { "boardHeight must be at least 1, was $boardHeight" }
        require(fleet.isNotEmpty()) { "fleet must not be empty" }

        val maxShipSize = maxOf(boardWidth, boardHeight)
        require(fleet.all { it in 1..maxShipSize }) { "every ship size must be in 1..$maxShipSize, was $fleet" }
        require(moveTimeLimit.isPositive()) { "moveTimeLimit must be positive, was $moveTimeLimit" }
        require(maxConsecutiveInvalidMoves >= 1) {
            "maxConsecutiveInvalidMoves must be at least 1, was $maxConsecutiveInvalidMoves"
        }
    }

    /** Size of the longest ship in [fleet]. */
    val maxShipSize: Int
        get() = TODO()

    companion object {
        const val DEFAULT_BOARD_WIDTH = 10
        const val DEFAULT_BOARD_HEIGHT = 10
        val DEFAULT_FLEET: List<Int> = listOf(5, 4, 4, 3, 3, 3, 2, 2, 2, 2)
        val DEFAULT_MOVE_TIME_LIMIT: Duration = 500.milliseconds
        const val DEFAULT_MAX_CONSECUTIVE_INVALID_MOVES = 3

        val DEFAULT = RulesConfig()
    }
}
