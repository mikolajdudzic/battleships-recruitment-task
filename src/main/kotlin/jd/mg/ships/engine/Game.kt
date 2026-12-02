package jd.mg.ships.engine

import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.rules.TargetBoard
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random

/**
 * One game between [player1] and [player2] under [config] (spec 4, 6; ADR 0004).
 *
 * - Placement: player 1 places the whole fleet, then player 2 (spec 3.3, 4).
 * - After `Failed` or a rule-invalid answer the same player is asked again, with equal arguments computed fresh.
 * - `TimedOut` on `chooseShip` or `chooseShot` forfeits at once.
 * - `maxConsecutiveInvalidMoves` consecutive invalid answers forfeit; any valid move resets the count.
 * - The first shooter is drawn once from [random] after both fleets are complete; [random] is used nowhere else.
 * - After every valid shot, whatever its result, the turn passes to `shooter.opponent`.
 * - The game ends at the shot that sinks the last ship; there is no compensating shot.
 * - `onShotResult` is not a move: `Failed` is ignored; `TimedOut` forfeits unless the shot won the game.
 * - Events go to [listener] as described in [GameEvent]; no player is called after `GameOver`.
 *
 * One instance plays one game: [play] is called once.
 */
internal class Game(
    private val config: RulesConfig,
    private val player1: Player,
    private val player2: Player,
    private val random: Random,
    private val listener: GameListener,
) {
    private val playerMap: Map<PlayerId, Player> = mapOf(PLAYER_1 to player1, PLAYER_2 to player2)
    private val fleetMap: Map<PlayerId, FleetPlacement> = PlayerId.entries.associateWith { FleetPlacement(config) }
    private var shotCountMap: Map<PlayerId, Int> = PlayerId.entries.associateWith { 0 }

    /** Plays the game to the end and returns the result that `GameOver` also carries. */
    fun play(): GameResult {
        // Player 2 places only if player 1 did not forfeit; an ending exists only when a player forfeited.
        val placementEnding: Ending? = placeFleet(PLAYER_1) ?: placeFleet(PLAYER_2)
        val ending: Ending = placementEnding ?: shootUntilEnd()

        return finish(ending)
    }

    /**
     * Asks [id] for ships until its fleet is complete (spec 3.3).
     * Returns the ending if [id] forfeits, or `null` when the fleet is complete.
     */
    private fun placeFleet(id: PlayerId): Ending? {
        val fleet: FleetPlacement = fleetMap.getValue(id)

        while (!fleet.isComplete) {
            val result: PlacementResult = placeNextShip(id, fleet)

            if (result is PlacementResult.Forfeit) return Ending(id.opponent, result.reason)
        }
        return null
    }

    /**
     * Asks [id] for one ship and adds it to [fleet] (`ShipPlaced`), asking again after an invalid answer.
     * Returns [PlacementResult.Accepted], or [PlacementResult.Forfeit] with the reason why [id] loses.
     */
    @Suppress("ReturnCount") // a retry loop has one exit per outcome: accepted, timeout, too many invalid answers
    private fun placeNextShip(id: PlayerId, fleet: FleetPlacement): PlacementResult {
        val player: Player = playerMap.getValue(id)

        repeat(config.maxConsecutiveInvalidMoves) {
            val answer: ShipAnswer = player.chooseShip(fleet.accepted, fleet.remainingShipSizes)

            if (answer is TimedOut) return PlacementResult.Forfeit(EndReason.TIMEOUT)
            if (answer is ShipChosen && fleet.place(answer.placement)) {
                listener.onEvent(GameEvent.ShipPlaced(id, answer.placement))
                return PlacementResult.Accepted
            }
        }
        return PlacementResult.Forfeit(EndReason.INVALID_MOVES)
    }

    /**
     * Shooting phase (spec 4): each player shoots the opponent's board, the first shooter is drawn once,
     * and the turn passes to `shooter.opponent` after every valid shot until a turn ends the game.
     */
    private fun shootUntilEnd(): Ending {
        val boardMap: Map<PlayerId, TargetBoard> =
            PlayerId.entries.associateWith { TargetBoard(config, fleetMap.getValue(it).accepted) }
        val firstShooter: PlayerId = drawFirstShooter()

        return generateSequence(firstShooter) { it.opponent }
            .firstNotNullOf { shooter -> takeTurn(shooter, boardMap.getValue(shooter.opponent)) }
    }

    /** The only use of [random] (spec 4, step 2). */
    private fun drawFirstShooter(): PlayerId = PlayerId.entries.random(random)

    /**
     * One turn of [shooter] at the opponent's [board]: asks for a shot until a valid one is fired.
     * Returns the ending if the turn ends the game, otherwise `null`.
     */
    @Suppress("ReturnCount") // a retry loop has one exit per outcome: shot fired, timeout, too many invalid answers
    private fun takeTurn(shooter: PlayerId, board: TargetBoard): Ending? {
        repeat(config.maxConsecutiveInvalidMoves) {
            val answer: ShotAnswer = playerMap.getValue(shooter).chooseShot(board.unshotPositionList())

            if (answer is TimedOut) return Ending(shooter.opponent, EndReason.TIMEOUT)
            if (answer is ShotChosen && board.isValidShot(answer.position)) {
                return fire(shooter, board, answer.position)
            }
        }
        return Ending(shooter.opponent, EndReason.INVALID_MOVES)
    }

    /**
     * Resolves a valid shot: count it, emit `ShotFired`, then report it to [shooter] (ADR 0004).
     * Sinking the last ship wins whatever `onShotResult` answered; otherwise its `TimedOut` forfeits
     * and `Failed` is ignored (spec 6).
     */
    private fun fire(shooter: PlayerId, board: TargetBoard, position: Position): Ending? {
        val shot: Shot = board.shoot(position)
        val shotCount: Int = shotCountMap.getValue(shooter) + 1

        shotCountMap = shotCountMap + (shooter to shotCount)
        listener.onEvent(GameEvent.ShotFired(shooter, shot))

        val report: ReportAnswer = playerMap.getValue(shooter).onShotResult(shot)

        return when {
            board.isFleetSunk -> Ending(shooter, EndReason.FLEET_SUNK)
            report is TimedOut -> Ending(shooter.opponent, EndReason.TIMEOUT)
            else -> null
        }
    }

    /** Builds the result, emits `GameOver` as the last event and returns the same value. */
    private fun finish(ending: Ending): GameResult {
        val result = GameResult(
            winner = ending.winner,
            endReason = ending.reason,
            player1ShotCount = shotCountMap.getValue(PLAYER_1),
            player2ShotCount = shotCountMap.getValue(PLAYER_2),
            player1Fleet = fleetMap.getValue(PLAYER_1).accepted,
            player2Fleet = fleetMap.getValue(PLAYER_2).accepted,
        )

        listener.onEvent(GameEvent.GameOver(result))
        return result
    }

    /** How the game ended, before the result is built. */
    private data class Ending(val winner: PlayerId, val reason: EndReason)

    /** The result of asking a player for one ship: it was accepted, or the player forfeits. */
    private sealed interface PlacementResult {
        data object Accepted : PlacementResult

        data class Forfeit(val reason: EndReason) : PlacementResult
    }
}
