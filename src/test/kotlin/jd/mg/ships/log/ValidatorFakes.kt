package jd.mg.ships.log

import jd.mg.ships.rules.RulesConfig
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** 5 x 3 board, fleet [2] (spec 11). */
internal val TINY = RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(2))

/** 5 x 3 board, two ships of size 2. */
internal val TWO_SHIPS = RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(2, 2))

/**
 * A valid game on [TWO_SHIPS], written by hand from spec 8 and 8.1. Player 1 shoots first and wins with its
 * fourth shot. Player 1: (0,0) and (0,2) horizontal. Player 2: (3,0) and (3,2) horizontal. Line numbers
 * (from 1) are the positions in this list: 1-2 place-ship, 3-9 shots, 10 game-over, 11-12 enemy-ship.
 * The bad logs of the validator tests are this game with one line replaced, removed or inserted.
 */
internal val BASE_EVENT_LIST: List<String> = listOf(
    "place-ship: size=2 pos=(0,0) dir=horizontal",
    "place-ship: size=2 pos=(0,2) dir=horizontal",
    "shot: pos=(3,0) result=hit",
    "enemy-shot: pos=(2,0) result=miss",
    "shot: pos=(4,0) result=sunk ship-size=2",
    "enemy-shot: pos=(2,1) result=miss",
    "shot: pos=(3,2) result=hit",
    "enemy-shot: pos=(2,2) result=miss",
    "shot: pos=(4,2) result=sunk ship-size=2",
    "game-over: result=win total-shots=4 enemy-total-shots=3",
    "enemy-ship: size=2 pos=(3,0) dir=horizontal",
    "enemy-ship: size=2 pos=(3,2) dir=horizontal",
)

/** A text block without its common indent, ended by the final line feed that every log has. */
internal fun lf(block: String): String = block.trimIndent() + "\n"

/** The events with the time stamp `12:00:00.mmm` before each, where `mmm` is the line number times [stepMillis]. */
internal fun logOf(eventList: List<String>, stepMillis: Int = 1): String {
    val lineList: List<String> = eventList.mapIndexed { index, event ->
        val millis: String = "%03d".format((index + 1) * stepMillis)

        "12:00:00.$millis $event"
    }

    return lineList.joinToString("\n") + "\n"
}

/** [eventList] with line [number] (from 1) replaced by [event]. */
internal fun replaceEventList(eventList: List<String>, number: Int, event: String): List<String> =
    eventList.take(number - 1) + event + eventList.drop(number)

/** [eventList] without line [number] (from 1). */
internal fun removeEventList(eventList: List<String>, number: Int): List<String> =
    eventList.take(number - 1) + eventList.drop(number)

/** [eventList] with [event] inserted so that it becomes line [number] (from 1). */
internal fun insertEventList(eventList: List<String>, number: Int, event: String): List<String> =
    eventList.take(number - 1) + event + eventList.drop(number - 1)

internal fun problemList(config: RulesConfig, text: String): List<LogProblem> =
    GameLogValidator(config).problemList(text)

/** The log has exactly one problem, of [kind] at [lineNumber]. */
internal fun assertOnlyProblem(config: RulesConfig, text: String, kind: ProblemKind, lineNumber: Int?) {
    val problems: List<LogProblem> = problemList(config, text)

    assertEquals(listOf(kind to lineNumber), problems.map { it.kind to it.lineNumber }, "problems: $problems")
}

/** Among the problems of the log is one of [kind] at [lineNumber]; other problems of the same defect are allowed. */
internal fun assertHasProblem(config: RulesConfig, text: String, kind: ProblemKind, lineNumber: Int?) {
    val problems: List<LogProblem> = problemList(config, text)

    assertTrue(
        problems.any { it.kind == kind && it.lineNumber == lineNumber },
        "expected $kind at line $lineNumber, got $problems",
    )
}

/** The sample log of the task, `src/test/resources/sample/`. */
internal fun sampleLog(): String {
    val stream = checkNotNull(GameLogParser::class.java.getResourceAsStream("/sample/ships-game-20261119-195948.log")) {
        "missing sample log"
    }

    return stream.use { String(it.readBytes(), Charsets.UTF_8) }
}

/** The line number of the [LogSyntaxException] that parsing [text] throws. */
internal fun parseFailureLine(text: String): Int =
    assertFailsWith<LogSyntaxException> { GameLogParser.parseEntryList(text) }.lineNumber
