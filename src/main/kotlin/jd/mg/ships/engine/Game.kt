package jd.mg.ships.engine

import jd.mg.ships.rules.RulesConfig
import kotlin.random.Random

/**
 * One game between [player1] and [player2] under [config] (spec 4, 6; ADR 0004).
 *
 * - Placement: player 1 places the whole fleet, then player 2 (spec 3.3, 4).
 * - After `Failed` or a rule-invalid answer the same player is asked again, with equal arguments computed fresh.
 * - `TimedOut` on `placeShip` or `chooseShot` forfeits at once.
 * - `maxConsecutiveInvalidMoves` consecutive invalid answers forfeit; any valid move resets the count.
 * - The first shooter is drawn once from [random] after both fleets are complete; [random] is used nowhere else.
 * - After every valid shot, whatever its result, the turn passes to `shooter.opponent`.
 * - The game ends at the shot that sinks the last ship; there is no compensating shot.
 * - `onShotResult` is not a move: `Failed` is ignored; `TimedOut` forfeits unless the shot won the game.
 * - Events go to [listener] as described in [GameEvent]; no player is called after `GameOver`.
 */
// Skeleton only: the logic commit uses every property and removes this suppression.
@Suppress("UnusedPrivateProperty")
internal class Game(
    private val config: RulesConfig,
    private val player1: Player,
    private val player2: Player,
    private val random: Random,
    private val listener: (GameEvent) -> Unit,
) {
    /** Plays the game to the end and returns the result that `GameOver` also carries. */
    fun play(): GameResult = TODO()
}
