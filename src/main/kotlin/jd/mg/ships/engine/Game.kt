package jd.mg.ships.engine

import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.PlacementValidation
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.rules.TargetBoard
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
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
 *
 * One instance plays one game: [play] is called once.
 */
internal class Game(
    private val config: RulesConfig,
    private val player1: Player,
    private val player2: Player,
    private val random: Random,
    private val listener: (GameEvent) -> Unit,
) {
    private val validation = PlacementValidation(config)
    private val fleets: Map<PlayerId, FleetPlacement> = PlayerId.entries.associateWith { FleetPlacement(config) }
    private var shotCounts: Map<PlayerId, Int> = PlayerId.entries.associateWith { 0 }

    /** Plays the game to the end and returns the result that `GameOver` also carries. */
    fun play(): GameResult {
        val ending = placeFleet(PLAYER_1) ?: placeFleet(PLAYER_2) ?: shootUntilEnd()

        return finish(ending)
    }

    /**
     * Asks [id] for ships until its fleet is complete (spec 3.3) and emits `ShipPlaced` per accepted ship.
     * Returns the ending if [id] forfeits, or `null` when the fleet is complete.
     */
    private tailrec fun placeFleet(id: PlayerId): Ending? {
        val fleet = fleets.getValue(id)

        if (fleet.isComplete) return null

        val outcome = requestMove(
            ask = { playerOf(id).placeShip(fleet.accepted, fleet.remainingShipSizes) },
            isValid = { ship -> validation.validatePlacement(fleet.accepted, ship) },
        )

        return when (outcome) {
            is MoveOutcome.Forfeit -> Ending(id.opponent, outcome.reason)
            is MoveOutcome.Accepted -> {
                accept(id, fleet, outcome.value)
                placeFleet(id)
            }
        }
    }

    /** Adds the already validated [ship] to [fleet] and reports it. */
    private fun accept(id: PlayerId, fleet: FleetPlacement, ship: ShipPlacement) {
        check(fleet.place(ship)) { "A validated ship was rejected: $ship" }
        listener(GameEvent.ShipPlaced(id, ship))
    }

    /**
     * Shooting phase (spec 4): each player shoots the opponent's board, the first shooter is drawn once,
     * and the turn passes to `shooter.opponent` after every valid shot until a turn ends the game.
     */
    private fun shootUntilEnd(): Ending {
        val boards = PlayerId.entries.associateWith { TargetBoard(config, fleets.getValue(it).accepted) }
        val firstShooter = drawFirstShooter()

        return generateSequence(firstShooter) { it.opponent }
            .firstNotNullOf { shooter -> takeTurn(shooter, boards.getValue(shooter.opponent)) }
    }

    /** The only use of [random] (spec 4, step 2). */
    private fun drawFirstShooter(): PlayerId = PlayerId.entries.random(random)

    /** One turn of [shooter] at the opponent's [board]; returns the ending if the turn ends the game. */
    private fun takeTurn(shooter: PlayerId, board: TargetBoard): Ending? {
        val outcome = requestMove(
            ask = { playerOf(shooter).chooseShot(board.unshotPositionList()) },
            isValid = board::isValidShot,
        )

        return when (outcome) {
            is MoveOutcome.Forfeit -> Ending(shooter.opponent, outcome.reason)
            is MoveOutcome.Accepted -> fire(shooter, board, outcome.value)
        }
    }

    /**
     * Resolves a valid shot: count it, emit `ShotFired`, then report it to [shooter] (ADR 0004).
     * Sinking the last ship wins whatever `onShotResult` answered; otherwise its `TimedOut` forfeits
     * and `Failed` is ignored (spec 6).
     */
    private fun fire(shooter: PlayerId, board: TargetBoard, position: Position): Ending? {
        val shot = board.shoot(position)

        shotCounts += shooter to shotCounts.getValue(shooter) + 1
        listener(GameEvent.ShotFired(shooter, shot))

        val report = playerOf(shooter).onShotResult(shot)

        return when {
            board.isFleetSunk -> Ending(shooter, EndReason.FLEET_SUNK)
            report is Answer.TimedOut -> Ending(shooter.opponent, EndReason.TIMEOUT)
            else -> null
        }
    }

    /**
     * The only place of the invalid-move and timeout rules (spec 6): calls [ask] until it answers a value
     * that passes [isValid]. `TimedOut` forfeits at once; `Failed` and rule-invalid answers are counted,
     * and `maxConsecutiveInvalidMoves` of them in a row forfeit. [ask] must compute its arguments fresh.
     * The counter [invalid] starts at zero for every move.
     */
    private tailrec fun <T : Any> requestMove(
        ask: () -> Answer<T>,
        isValid: (T) -> Boolean,
        invalid: Int = 0,
    ): MoveOutcome<T> {
        val answer = ask()
        val next = invalid + 1

        return when {
            answer is Answer.TimedOut -> MoveOutcome.Forfeit(EndReason.TIMEOUT)
            answer is Answer.Answered && isValid(answer.value) -> MoveOutcome.Accepted(answer.value)
            next >= config.maxConsecutiveInvalidMoves -> MoveOutcome.Forfeit(EndReason.INVALID_MOVES)
            else -> requestMove(ask, isValid, next)
        }
    }

    /** Builds the result, emits `GameOver` as the last event and returns the same value. */
    private fun finish(ending: Ending): GameResult {
        val result = GameResult(
            winner = ending.winner,
            endReason = ending.reason,
            player1ShotCount = shotCounts.getValue(PLAYER_1),
            player2ShotCount = shotCounts.getValue(PLAYER_2),
            player1Fleet = fleets.getValue(PLAYER_1).accepted,
            player2Fleet = fleets.getValue(PLAYER_2).accepted,
        )

        listener(GameEvent.GameOver(result))
        return result
    }

    private fun playerOf(id: PlayerId): Player = when (id) {
        PLAYER_1 -> player1
        PLAYER_2 -> player2
    }

    /** How the game ended, before the result is built. */
    private data class Ending(val winner: PlayerId, val reason: EndReason)

    /** The outcome of one move request: a valid answer or a forfeit. */
    private sealed interface MoveOutcome<out T : Any> {
        data class Accepted<T : Any>(val value: T) : MoveOutcome<T>

        data class Forfeit(val reason: EndReason) : MoveOutcome<Nothing>
    }
}
