package jd.mg.ships.log

import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.rules.TargetBoard
import jd.mg.ships.tournament.api.Shot

/**
 * Replays [shotList] against the other player's accepted fleet with the rules core (spec 8.1.3), in file order.
 * The replayed result, not the logged one, drives the game on, and each shot after the first belongs to the
 * opponent of the shooter before it (spec 4). An incomplete fleet (a fleet mismatch) is not a whole fleet: the
 * results of shots at it are not compared, and sinking its accepted ships does not end the game.
 */
internal class ShotReplay(config: RulesConfig, fleets: LogFleets, shotList: List<ShotEntry>) {
    /** At most one problem per shot line, in file order. */
    val problemList: List<LogProblem>

    /** The player who sank the whole complete fleet of the other one, or null when the replay sinks none. */
    val winner: PlayerId?

    init {
        val player1Board = TargetBoard(config, fleets.player1Fleet)
        val player2Board = TargetBoard(config, fleets.player2Fleet)
        var problems: List<LogProblem> = emptyList()
        var sinker: PlayerId? = null
        var previousShooter: PlayerId? = null

        for (entry in shotList) {
            val isAtPlayer2: Boolean = entry.shooter == PlayerId.PLAYER_1
            val board: TargetBoard = if (isAtPlayer2) player2Board else player1Board
            val isTargetComplete: Boolean = if (isAtPlayer2) fleets.isPlayer2Complete else fleets.isPlayer1Complete
            val kind: ProblemKind? = when {
                sinker != null -> ProblemKind.SHOT_AFTER_FINAL_SINK
                !board.isValidShot(entry.position) -> ProblemKind.INVALID_SHOT
                else -> shootProblem(entry, board, isTargetComplete, previousShooter)
            }

            if (sinker == null && isTargetComplete && board.isFleetSunk) sinker = entry.shooter
            if (kind != null) problems = problems + LogProblem(entry.lineNumber, kind, "shot line breaks spec 8.1.3")
            previousShooter = entry.shooter
        }
        problemList = problems
        winner = sinker
    }

    /** Shoots [entry] at [board]; the logged result is compared only against a complete fleet. */
    private fun shootProblem(
        entry: ShotEntry,
        board: TargetBoard,
        isTargetComplete: Boolean,
        previousShooter: PlayerId?,
    ): ProblemKind? {
        val shot: Shot = board.shoot(entry.position)
        val resultMatches: Boolean = shot.result == entry.result && shot.sunkShip?.size == entry.sunkShipSize

        return when {
            entry.shooter == previousShooter -> ProblemKind.NOT_ALTERNATING
            isTargetComplete && !resultMatches -> ProblemKind.WRONG_SHOT_RESULT
            else -> null
        }
    }
}
