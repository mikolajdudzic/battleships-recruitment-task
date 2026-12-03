package jd.mg.ships.log

import jd.mg.ships.rules.PlayerId
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.ShotResult
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

/** A line that does not follow the grammar of spec 8; [lineNumber] counts from 1 (0 for a defect of the whole text). */
internal class LogSyntaxException(val lineNumber: Int, message: String) : IllegalArgumentException(message)

/** Parses the text of a game log by the grammar of spec 8. It checks syntax only, never the rules of the game. */
internal object GameLogParser {
    private val lineRegex = Regex("""([0-9]{2}:[0-9]{2}:[0-9]{2}\.[0-9]{3}) ([a-z-]+): (.*)""")
    private val shipRegex = Regex("""size=([0-9]+) pos=(\S+) dir=(horizontal|vertical)""")
    private val shotRegex = Regex("""pos=(\S+) result=(miss|hit|sunk ship-size=([0-9]+))""")
    private val positionRegex = Regex("""\(([0-9]+),([0-9]+)\)""")
    private val gameOverRegex = Regex("""result=(win|loss) total-shots=([0-9]+) enemy-total-shots=([0-9]+)""")
    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withResolverStyle(ResolverStyle.STRICT)

    /**
     * Returns one entry per line, in file order. Throws [LogSyntaxException] for the first line that breaks the
     * grammar: wrong keyword or spacing, a time that is not `HH:mm:ss.SSS` on a 24 h clock, a number that is not
     * digits or does not fit an `Int`, an unknown direction or result, a `CR`, an empty line, or a text that is
     * empty or does not end with a line feed.
     */
    fun parseEntryList(text: String): List<LogEntry> {
        if (text.isEmpty() || !text.endsWith("\n")) throw LogSyntaxException(0, "the log must end with a line feed")

        val lineList: List<String> = text.dropLast(1).split("\n")

        return lineList.mapIndexed { index, line -> parseLine(index + 1, line) }
    }

    private fun parseLine(lineNumber: Int, line: String): LogEntry {
        val match: MatchResult = lineRegex.matchEntire(line) ?: fail(lineNumber, "not `time event: fields`")
        val (timeText, keyword, fields) = match.destructured
        val time: LocalTime = parseTime(lineNumber, timeText)

        return when (keyword) {
            "place-ship" -> PlaceShipEntry(lineNumber, time, parseShip(lineNumber, fields))
            "shot" -> parseShot(lineNumber, time, PlayerId.PLAYER_1, fields)
            "enemy-shot" -> parseShot(lineNumber, time, PlayerId.PLAYER_2, fields)
            "game-over" -> parseGameOver(lineNumber, time, fields)
            "enemy-ship" -> EnemyShipEntry(lineNumber, time, parseShip(lineNumber, fields))
            else -> fail(lineNumber, "unknown event `$keyword`")
        }
    }

    private fun parseTime(lineNumber: Int, text: String): LocalTime = try {
        LocalTime.parse(text, timeFormatter)
    } catch (e: DateTimeParseException) {
        fail(lineNumber, "not a time of day: ${e.parsedString}")
    }

    private fun parseShip(lineNumber: Int, fields: String): ShipPlacement {
        val match: MatchResult = shipRegex.matchEntire(fields) ?: fail(lineNumber, "not `size=n pos=(x,y) dir=...`")
        val (size, positionText, directionText) = match.destructured
        val position: Position = parsePosition(lineNumber, positionText)

        return ShipPlacement(number(lineNumber, size), position, Direction.valueOf(directionText.uppercase()))
    }

    private fun parseShot(lineNumber: Int, time: LocalTime, shooter: PlayerId, fields: String): ShotEntry {
        val match: MatchResult = shotRegex.matchEntire(fields) ?: fail(lineNumber, "not `pos=(x,y) result=...`")
        val (positionText, result, sunkShipSize) = match.destructured
        val position: Position = parsePosition(lineNumber, positionText)

        return when (result) {
            "miss" -> ShotEntry(lineNumber, time, shooter, position, ShotResult.MISS, null)
            "hit" -> ShotEntry(lineNumber, time, shooter, position, ShotResult.HIT, null)
            else -> ShotEntry(lineNumber, time, shooter, position, ShotResult.SUNK, number(lineNumber, sunkShipSize))
        }
    }

    private fun parseGameOver(lineNumber: Int, time: LocalTime, fields: String): GameOverEntry {
        val match: MatchResult =
            gameOverRegex.matchEntire(fields) ?: fail(lineNumber, "not `result=... total-shots=n ...`")
        val (result, player1ShotCount, player2ShotCount) = match.destructured
        val winner: PlayerId = if (result == "win") PlayerId.PLAYER_1 else PlayerId.PLAYER_2

        return GameOverEntry(
            lineNumber,
            time,
            winner,
            number(lineNumber, player1ShotCount),
            number(lineNumber, player2ShotCount),
        )
    }

    private fun parsePosition(lineNumber: Int, text: String): Position {
        val match: MatchResult = positionRegex.matchEntire(text) ?: fail(lineNumber, "not `(x,y)`: $text")
        val (x, y) = match.destructured

        return Position(number(lineNumber, x), number(lineNumber, y))
    }

    private fun number(lineNumber: Int, digits: String): Int =
        digits.toIntOrNull() ?: fail(lineNumber, "number out of range: $digits")

    private fun fail(lineNumber: Int, message: String): Nothing =
        throw LogSyntaxException(lineNumber, "line $lineNumber: $message")
}
