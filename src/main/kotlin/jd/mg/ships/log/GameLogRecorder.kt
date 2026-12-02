package jd.mg.ships.log

import jd.mg.ships.engine.GameEvent
import jd.mg.ships.engine.GameListener
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** One log line: the [instant] it was stamped at and its event [text] without the time prefix. */
internal data class LogLine(val instant: Instant, val text: String)

/**
 * Projects the events of one game to player 1's log (spec 8, D7). Each line is stamped from [clock] when the
 * event is received, so `game-over` and every `enemy-ship` line carry the time of the end of the game.
 * Nothing is written here; [GameLogFileWriter] writes the text once.
 */
@Suppress("UnusedPrivateProperty") // skeleton: used by the logic commit
internal class GameLogRecorder(private val clock: Clock) : GameListener {
    /** The lines recorded so far, in event order. */
    val lineList: List<LogLine>
        get() = TODO()

    /** The time zone of the clock: the one in which the times of day and the file name are written. */
    val zone: ZoneId
        get() = TODO()

    /** The instant of the first line, or `null` while there is none; names the log file (D7). */
    val firstInstant: Instant?
        get() = TODO()

    override fun onEvent(event: GameEvent): Unit = TODO()

    /** All lines as `HH:mm:ss.SSS text`, each ended by LF, with the time of day in `clock.zone`. */
    fun text(): String = TODO()
}
