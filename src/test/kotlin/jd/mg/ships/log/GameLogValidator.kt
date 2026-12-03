package jd.mg.ships.log

import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.RulesConfig

/** Checks a finished game log against the rules of [config] (spec 8.1). Replays the shots with the rules core. */
internal class GameLogValidator(private val config: RulesConfig) {
    /**
     * Returns the problems found, in file order; an empty list means the log is valid.
     * A syntax error is the only problem returned for its text.
     */
    fun problemList(text: String): List<LogProblem> {
        val problemList: List<LogProblem> = try {
            entryProblemList(GameLogParser.parseEntryList(text))
        } catch (e: LogSyntaxException) {
            listOf(LogProblem(e.lineNumber.takeIf { it > 0 }, ProblemKind.SYNTAX, e.message.orEmpty()))
        }

        return problemList.sortedBy { it.lineNumber ?: Int.MAX_VALUE }
    }

    private fun entryProblemList(entryList: List<LogEntry>): List<LogProblem> {
        val orderProblem: LogProblem? = orderProblem(entryList)
        val timeProblemList: List<LogProblem> = timeProblemList(entryList)
        val restProblemList: List<LogProblem> = if (orderProblem != null) {
            listOf(orderProblem)
        } else {
            gameProblemList(entryList)
        }

        return timeProblemList + restProblemList
    }

    /** 8.1.1: the first line that cannot follow the line before it, or a missing game-over at the end. */
    private fun orderProblem(entryList: List<LogEntry>): LogProblem? {
        val first: LogEntry = entryList.first()
        val misplacedPair: Pair<LogEntry, LogEntry>? =
            entryList.zipWithNext().firstOrNull { (previous, entry) -> !canFollow(previous, entry) }
        val last: LogEntry = entryList.last()

        return when {
            first is EnemyShipEntry -> LogProblem(first.lineNumber, ProblemKind.ORDER, "line out of order")
            misplacedPair != null -> LogProblem(misplacedPair.second.lineNumber, ProblemKind.ORDER, "line out of order")
            last !is GameOverEntry && last !is EnemyShipEntry -> LogProblem(null, ProblemKind.ORDER, "no game-over")
            else -> null
        }
    }

    private fun canFollow(previous: LogEntry, entry: LogEntry): Boolean = when (entry) {
        is PlaceShipEntry -> previous is PlaceShipEntry
        is ShotEntry, is GameOverEntry -> previous !is GameOverEntry && previous !is EnemyShipEntry
        is EnemyShipEntry -> previous is GameOverEntry || previous is EnemyShipEntry
    }

    private fun timeProblemList(entryList: List<LogEntry>): List<LogProblem> = entryList.zipWithNext()
        .filter { (previous, entry) -> entry.time < previous.time }
        .map { (_, entry) -> LogProblem(entry.lineNumber, ProblemKind.TIME_DECREASES, "time decreases") }

    /** Checks of a log in the right line order: exactly one game-over, after every shot line. */
    private fun gameProblemList(entryList: List<LogEntry>): List<LogProblem> {
        val gameOver: GameOverEntry = entryList.filterIsInstance<GameOverEntry>().single()
        val shotList: List<ShotEntry> = entryList.filterIsInstance<ShotEntry>()
        val fleets = LogFleets(config, entryList)
        val replay = ShotReplay(config, fleets, shotList)
        val outcomeProblemList: List<LogProblem> = fleets.outcomeProblemList(gameOver, replay.winner)

        return fleets.invalidPlacementList + outcomeProblemList + replay.problemList +
            listOfNotNull(countProblem(shotList, gameOver))
    }

    /** 8.1.4: every shot line counts, also an invalid one. */
    private fun countProblem(shotList: List<ShotEntry>, gameOver: GameOverEntry): LogProblem? {
        val player1ShotCount: Int = shotList.count { it.shooter == PlayerId.PLAYER_1 }
        val player2ShotCount: Int = shotList.size - player1ShotCount
        val countsMatch: Boolean =
            gameOver.player1ShotCount == player1ShotCount && gameOver.player2ShotCount == player2ShotCount

        return if (countsMatch) {
            null
        } else {
            LogProblem(
                gameOver.lineNumber,
                ProblemKind.SHOT_COUNT_MISMATCH,
                "the log has $player1ShotCount and $player2ShotCount shots",
            )
        }
    }
}
