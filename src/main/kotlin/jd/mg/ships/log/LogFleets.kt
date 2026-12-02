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
    private val player1Placement = FleetPlacement(config)
    private val player2Placement = FleetPlacement(config)

    /** One INVALID_PLACEMENT per ship line that the placement rules reject; a rejected ship is not accepted. */
    val invalidPlacementList: List<LogProblem> = entryList.mapNotNull(::place)

    val player1Fleet: List<ShipPlacement>
        get() = player1Placement.accepted

    val player2Fleet: List<ShipPlacement>
        get() = player2Placement.accepted

    /** At least one fleet is incomplete: the game was forfeited during placement (spec 8, 8.1.2). */
    val isPlacementForfeit: Boolean
        get() = !player1Placement.isComplete || !player2Placement.isComplete

    /**
     * FLEET_MISMATCH and RESULT_MISMATCH (spec 8.1.2, 8.1.5). [replayWinner] is the player whose shots sank the whole
     * other fleet, or null.
     */
    fun outcomeProblemList(gameOver: GameOverEntry, replayWinner: PlayerId?): List<LogProblem> =
        if (isPlacementForfeit) {
            forfeitProblemList(gameOver)
        } else {
            fleetMismatchList() + listOfNotNull(resultProblem(gameOver, replayWinner))
        }

    /**
     * After a forfeit during placement: no shot lines, no `enemy-ship` lines when player 1's fleet is incomplete,
     * and the first player with an incomplete fleet loses.
     */
    private fun forfeitProblemList(gameOver: GameOverEntry): List<LogProblem> {
        val loser: PlayerId = if (player1Placement.isComplete) PlayerId.PLAYER_2 else PlayerId.PLAYER_1
        val firstShot: ShotEntry? = entryList.filterIsInstance<ShotEntry>().firstOrNull()
        val firstEnemyShip: EnemyShipEntry? = entryList.filterIsInstance<EnemyShipEntry>().firstOrNull()
        val enemyShipAfterLoss: EnemyShipEntry? = firstEnemyShip.takeIf { loser == PlayerId.PLAYER_1 }

        return listOfNotNull(
            problem(firstShot, ProblemKind.FLEET_MISMATCH, "a shot after a forfeit during placement"),
            problem(enemyShipAfterLoss, ProblemKind.FLEET_MISMATCH, "enemy-ship after an incomplete fleet of player 1"),
            resultProblem(gameOver, loser.opponent),
        )
    }

    /** Outside a forfeit during placement, the ship lines of each player are the configured fleet as a multiset. */
    private fun fleetMismatchList(): List<LogProblem> {
        val player1SizeList: List<Int> = entryList.filterIsInstance<PlaceShipEntry>().map { it.ship.size }
        val player2SizeList: List<Int> = entryList.filterIsInstance<EnemyShipEntry>().map { it.ship.size }

        return listOfNotNull(sizeMismatch(player1SizeList, "place-ship"), sizeMismatch(player2SizeList, "enemy-ship"))
    }

    private fun place(entry: LogEntry): LogProblem? {
        val accepted: Boolean = when (entry) {
            is PlaceShipEntry -> player1Placement.place(entry.ship)
            is EnemyShipEntry -> player2Placement.place(entry.ship)
            else -> true
        }

        return problem(entry.takeUnless { accepted }, ProblemKind.INVALID_PLACEMENT, "the ship breaks spec 3.2")
    }

    private fun sizeMismatch(sizeList: List<Int>, keyword: String): LogProblem? {
        val message = "$keyword sizes $sizeList are not the fleet ${config.fleet}"

        return if (sizeList.sorted() ==
            config.fleet.sorted()
        ) {
            null
        } else {
            LogProblem(null, ProblemKind.FLEET_MISMATCH, message)
        }
    }

    private fun resultProblem(gameOver: GameOverEntry, winner: PlayerId?): LogProblem? {
        val wrongWinner: GameOverEntry? = gameOver.takeIf { winner != null && it.winner != winner }

        return problem(wrongWinner, ProblemKind.RESULT_MISMATCH, "the winner must be $winner")
    }

    private fun problem(entry: LogEntry?, kind: ProblemKind, message: String): LogProblem? =
        entry?.let { LogProblem(it.lineNumber, kind, message) }
}
