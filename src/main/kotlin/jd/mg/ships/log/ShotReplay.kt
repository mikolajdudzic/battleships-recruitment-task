package jd.mg.ships.log

import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.rules.TargetBoard
import jd.mg.ships.tournament.api.Shot

/**
 * Replays the shot lines against the other player's accepted fleet with the rules core (spec 8.1.3). The replayed
 * result, not the logged one, drives the game on, and the next shooter is the opponent of the last one (spec 4).
 * After a forfeit during placement a fleet is incomplete, so sinking it does not end the game.
 */
internal class ShotReplay(config: RulesConfig, fleets: LogFleets) {
    private val player1Board = TargetBoard(config, fleets.player1Fleet)
    private val player2Board = TargetBoard(config, fleets.player2Fleet)
    private val canEndBySinking: Boolean = !fleets.isPlacementForfeit
    private var nextShooter: PlayerId? = null

    /** The player who sank the whole complete fleet of the other one, or null when the replay sinks none. */
    var winner: PlayerId? = null
        private set

    /** At most one problem per shot line, in file order. */
    fun problemList(shotList: List<ShotEntry>): List<LogProblem> = shotList.mapNotNull(::replay)

    private fun replay(entry: ShotEntry): LogProblem? {
        val expectedShooter: PlayerId? = nextShooter
        val board: TargetBoard = if (entry.shooter == PlayerId.PLAYER_1) player2Board else player1Board
        val kind: ProblemKind? = when {
            winner != null -> ProblemKind.SHOT_AFTER_FINAL_SINK
            !board.isValidShot(entry.position) -> ProblemKind.INVALID_SHOT
            else -> shootProblem(entry, board, expectedShooter)
        }

        nextShooter = entry.shooter.opponent
        return kind?.let { LogProblem(entry.lineNumber, it, "shot line breaks spec 8.1.3") }
    }

    private fun shootProblem(entry: ShotEntry, board: TargetBoard, expectedShooter: PlayerId?): ProblemKind? {
        val shot: Shot = board.shoot(entry.position)

        if (canEndBySinking && board.isFleetSunk) winner = entry.shooter
        return when {
            expectedShooter != null && entry.shooter != expectedShooter -> ProblemKind.NOT_ALTERNATING
            shot.result != entry.result || shot.sunkShip?.size != entry.sunkShipSize -> ProblemKind.WRONG_SHOT_RESULT
            else -> null
        }
    }
}
