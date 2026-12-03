package jd.mg.ships.log

import jd.mg.ships.engine.GameEvent
import jd.mg.ships.engine.GameListener
import jd.mg.ships.rules.PlayerId
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** One log line: the [instant] it was stamped at and its event [text] without the time prefix. */
internal data class LogLine(val instant: Instant, val text: String)

/**
 * Projects the events of one game to player 1's log (spec 8). Each line is stamped from [clock] when the
 * event is received, so `game-over` and every `enemy-ship` line carry the time of the end of the game.
 * Nothing is written here; [GameLogFileWriter] writes the text once.
 */
internal class GameLogRecorder(private val clock: Clock) : GameListener {
    private val lines: MutableList<LogLine> = mutableListOf()

    /** The lines recorded so far, in event order. */
    val lineList: List<LogLine>
        get() = lines.toList()

    /** The time zone of the clock: the one in which the times of day and the file name are written. */
    val zone: ZoneId
        get() = clock.zone

    /** The instant of the first line, or `null` while there is none; names the log file (spec 8). */
    val firstInstant: Instant?
        get() = lines.firstOrNull()?.instant

    override fun onEvent(event: GameEvent) {
        val instant: Instant = clock.instant()

        when (event) {
            is GameEvent.ShipPlaced -> if (event.player == PlayerId.PLAYER_1) {
                lines.add(LogLine(instant, LogFormat.placeShipLine(event.ship)))
            }
            is GameEvent.ShotFired -> lines.add(LogLine(instant, shotText(event)))
            is GameEvent.GameOver -> recordGameOver(event, instant)
        }
    }

    /** All lines as `HH:mm:ss.SSS text`, each ended by LF, with the time of day in `clock.zone`. */
    fun text(): String = lines.joinToString("") { line ->
        "${LogFormat.time(line.instant.atZone(zone).toLocalTime())} ${line.text}\n"
    }

    private fun shotText(event: GameEvent.ShotFired): String = if (event.shooter == PlayerId.PLAYER_1) {
        LogFormat.shotLine(event.shot)
    } else {
        LogFormat.enemyShotLine(event.shot)
    }

    private fun recordGameOver(event: GameEvent.GameOver, instant: Instant) {
        val gameOver = LogLine(instant, LogFormat.gameOverLine(event.result))
        val enemyShipList: List<LogLine> =
            event.result.player2Fleet.map { ship -> LogLine(instant, LogFormat.enemyShipLine(ship)) }

        lines.add(gameOver)
        lines.addAll(enemyShipList)
    }
}
