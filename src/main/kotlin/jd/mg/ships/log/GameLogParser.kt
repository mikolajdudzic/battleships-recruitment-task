package jd.mg.ships.log

/** A line that does not follow the grammar of spec 8; [lineNumber] counts from 1 (0 for a defect of the whole text). */
internal class LogSyntaxException(val lineNumber: Int, message: String) : IllegalArgumentException(message)

/** Parses the text of a game log by the grammar of spec 8. It checks syntax only, never the rules of the game. */
internal object GameLogParser {
    /**
     * Returns one entry per line, in file order. Throws [LogSyntaxException] for the first line that breaks the
     * grammar: wrong keyword or spacing, a time that is not `HH:mm:ss.SSS` on a 24 h clock, a number that is not
     * digits or does not fit an `Int`, an unknown direction or result, a `CR`, an empty line, or a text that is
     * empty or does not end with a line feed.
     */
    @Suppress("UNUSED_PARAMETER") // skeleton, TDD step 4b
    fun parse(text: String): List<LogEntry> = TODO("step 4b")
}
