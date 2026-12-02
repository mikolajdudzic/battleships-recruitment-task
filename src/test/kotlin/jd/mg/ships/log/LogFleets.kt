package jd.mg.ships.log

import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.ShipPlacement

/**
 * Both fleets of a log, accepted ship by ship with the placement rules of the core (spec 3.2, 8.1.2).
 * Player 1's fleet comes from the `place-ship` lines, player 2's from the `enemy-ship` lines.
 */
internal class LogFleets(private val config: RulesConfig, private val entryList: List<LogEntry>) {
    /** One INVALID_PLACEMENT per ship line that the placement rules reject; a rejected ship is not accepted. */
    val invalidPlacementList: List<LogProblem>
    val player1Fleet: List<ShipPlacement>
    val player2Fleet: List<ShipPlacement>

    /** Every configured ship of player 1 is accepted. */
    val isPlayer1Complete: Boolean

    /** Every configured ship of player 2 is accepted. */
    val isPlayer2Complete: Boolean

    /** A fleet is incomplete and there are no shot lines: the game was forfeited during placement (spec 8, 8.1.2). */
    val isPlacementForfeit: Boolean

    init {
        val player1Placement = FleetPlacement(config)
        val player2Placement = FleetPlacement(config)
        var problemList: List<LogProblem> = emptyList()

        for (entry in entryList) {
            val accepted: Boolean = when (entry) {
                is PlaceShipEntry -> player1Placement.place(entry.ship)
                is EnemyShipEntry -> player2Placement.place(entry.ship)
                else -> true
            }

            if (!accepted) {
                problemList = problemList +
                    LogProblem(entry.lineNumber, ProblemKind.INVALID_PLACEMENT, "the ship breaks spec 3.2")
            }
        }
        invalidPlacementList = problemList
        player1Fleet = player1Placement.accepted
        player2Fleet = player2Placement.accepted
        isPlayer1Complete = player1Placement.isComplete
        isPlayer2Complete = player2Placement.isComplete
        isPlacementForfeit = !(isPlayer1Complete && isPlayer2Complete) && entryList.none { it is ShotEntry }
    }

    /**
     * FLEET_MISMATCH and RESULT_MISMATCH (spec 8.1.2, 8.1.5). [replayWinner] is the player whose shots sank the whole
     * complete fleet of the other one, or null.
     */
    fun outcomeProblemList(gameOver: GameOverEntry, replayWinner: PlayerId?): List<LogProblem> =
        if (isPlacementForfeit) {
            forfeitProblemList(gameOver)
        } else {
            fleetMismatchList() + listOfNotNull(resultProblem(gameOver, replayWinner))
        }

    /**
     * After a forfeit during placement: no `enemy-ship` lines when player 1's fleet is incomplete, and the first
     * player with an incomplete fleet loses.
     */
    private fun forfeitProblemList(gameOver: GameOverEntry): List<LogProblem> {
        val loser: PlayerId = if (isPlayer1Complete) PlayerId.PLAYER_2 else PlayerId.PLAYER_1
        val firstEnemyShip: EnemyShipEntry? = entryList.filterIsInstance<EnemyShipEntry>().firstOrNull()
        val enemyShipProblem: LogProblem? = if (loser == PlayerId.PLAYER_1 && firstEnemyShip != null) {
            LogProblem(
                firstEnemyShip.lineNumber,
                ProblemKind.FLEET_MISMATCH,
                "enemy-ship after an incomplete fleet of player 1",
            )
        } else {
            null
        }

        return listOfNotNull(enemyShipProblem, resultProblem(gameOver, loser.opponent))
    }

    /** Outside a forfeit during placement, the ship lines of each player are the configured fleet as a multiset. */
    private fun fleetMismatchList(): List<LogProblem> {
        val player1SizeList: List<Int> = entryList.filterIsInstance<PlaceShipEntry>().map { it.ship.size }
        val player2SizeList: List<Int> = entryList.filterIsInstance<EnemyShipEntry>().map { it.ship.size }

        return listOfNotNull(sizeMismatch(player1SizeList, "place-ship"), sizeMismatch(player2SizeList, "enemy-ship"))
    }

    private fun sizeMismatch(sizeList: List<Int>, keyword: String): LogProblem? {
        val matchesFleet: Boolean = sizeList.sorted() == config.fleet.sorted()

        return if (matchesFleet) {
            null
        } else {
            LogProblem(null, ProblemKind.FLEET_MISMATCH, "$keyword sizes $sizeList are not the fleet ${config.fleet}")
        }
    }

    private fun resultProblem(gameOver: GameOverEntry, winner: PlayerId?): LogProblem? =
        if (winner != null && gameOver.winner != winner) {
            LogProblem(gameOver.lineNumber, ProblemKind.RESULT_MISMATCH, "the winner must be $winner")
        } else {
            null
        }
}
