package jd.mg.ships

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.bot.TournamentBot
import jd.mg.ships.log.GameLogValidator
import jd.mg.ships.log.LogFormat
import jd.mg.ships.log.PLUS_TWO
import jd.mg.ships.log.SAMPLE_START
import jd.mg.ships.log.SteppingClock
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import org.junit.jupiter.api.function.ThrowingSupplier
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** One match through the real engine, bot guards, recorder and file writer, into a temporary directory. */
class MatchRunnerTest {
    @TempDir
    lateinit var directory: Path

    private val config: RulesConfig = RulesConfig.DEFAULT
    private val out = ByteArrayOutputStream()
    private val err = ByteArrayOutputStream()

    /** The file name of the sample log: the first line is stamped 19:59:48.680 in +02:00 (spec 8, D7). */
    private val expectedName = "ships-game-20261119-195948.log"

    private fun runner(
        seed: Int = 1,
        target: Path = directory,
        rules: RulesConfig = config,
        player1: Bot = TournamentBot(Random(seed)),
        player2: Bot = RandomBot(rules, Random(seed + 1)),
    ): MatchRunner = MatchRunner(
        directory = target,
        clock = SteppingClock(SAMPLE_START, STEP_MILLIS, PLUS_TWO),
        random = Random(seed),
        config = rules,
        player1 = player1,
        player2 = player2,
        out = PrintStream(out),
        err = PrintStream(err),
    )

    private fun fileNameList(): List<String> =
        Files.list(directory).use { stream -> stream.map { it.fileName.toString() }.toList() }

    private fun logLineList(): List<String> = Files.readAllLines(directory.resolve(expectedName))

    @Test
    fun `a played match exits with 0 and writes one log`() {
        val exitCode: Int = runner().run()

        assertEquals(MatchRunner.EXIT_OK, exitCode)
        assertEquals(listOf(expectedName), fileNameList())
    }

    @Test
    fun `the file is named from the first line, not from the last one`() {
        runner().run()

        // The clock advances by 50 ms per line, so a whole match crosses many seconds.
        assertTrue(logLineList().first().startsWith("19:59:48.680 "), logLineList().first())
        assertTrue(
            !logLineList().last().startsWith("19:59:48"),
            "the last line is stamped later: ${logLineList().last()}",
        )
    }

    @Test
    fun `the log is valid for the rules, on every seed`() {
        for (seed in 0 until SEED_COUNT) {
            val seedDirectory: Path = Files.createDirectory(directory.resolve("seed-$seed"))
            val exitCode: Int = runner(seed, seedDirectory).run()
            val text: String = Files.readString(seedDirectory.resolve(expectedName))

            assertEquals(MatchRunner.EXIT_OK, exitCode, "seed $seed")
            assertEquals(emptyList(), GameLogValidator(config).validate(text), "seed $seed")
            assertEquals(config.fleet.size, text.lines().count { " place-ship: " in it }, "seed $seed: ships placed")
            assertTrue(" shot: " in text, "seed $seed: player 1 shot")
        }
    }

    @Test
    fun `player 1 is the tournament bot and player 2 the random baseline when no bots are injected`() {
        val otherDirectory: Path = Files.createDirectory(directory.resolve("explicit"))
        val random = Random(SAME_SEED)
        val explicit = MatchRunner(
            directory = otherDirectory,
            clock = SteppingClock(SAMPLE_START, STEP_MILLIS, PLUS_TWO),
            random = random,
            player1 = TournamentBot(random),
            player2 = RandomBot(config, random),
            out = PrintStream(out),
            err = PrintStream(err),
        )
        val byDefault = MatchRunner(
            directory = directory,
            clock = SteppingClock(SAMPLE_START, STEP_MILLIS, PLUS_TWO),
            random = Random(SAME_SEED),
            out = PrintStream(out),
            err = PrintStream(err),
        )

        explicit.run()
        byDefault.run()

        val expected: String = Files.readString(otherDirectory.resolve(expectedName))

        assertTrue(" shot: " in expected, "the explicit match was played")
        assertEquals(expected, Files.readString(directory.resolve(expectedName)))
    }

    @Test
    fun `the log shows the ships of player 1 as placed, and the ships of player 2 at the end`() {
        runner(player1 = HandMadeBot()).run()

        val textList: List<String> = logLineList().map { it.substringAfter(' ') }
        val expected: List<String> = HAND_MADE_FLEET.map { LogFormat.placeShipLine(it) }

        assertEquals(expected, textList.filter { it.startsWith("place-ship") })
        assertEquals(config.fleet.size, textList.count { it.startsWith("enemy-ship") })
        assertTrue(textList.indexOf(expected.last()) < textList.indexOfFirst { it.startsWith("game-over") })
    }

    @Test
    fun `the same seed gives the same log and different seeds give different logs`() {
        val otherDirectory: Path = Files.createDirectory(directory.resolve("other"))
        val differentDirectory: Path = Files.createDirectory(directory.resolve("different"))

        runner(seed = 5).run()
        runner(seed = 5, target = otherDirectory).run()
        runner(seed = 6, target = differentDirectory).run()

        val first: String = Files.readString(directory.resolve(expectedName))

        assertEquals(first, Files.readString(otherDirectory.resolve(expectedName)))
        assertTrue(first != Files.readString(differentDirectory.resolve(expectedName)))
    }

    @Test
    fun `the path of the log is printed and nothing goes to the error stream`() {
        runner().run()

        assertTrue(directory.resolve(expectedName).toString() in out.toString(Charsets.UTF_8))
        assertEquals("", err.toString(Charsets.UTF_8))
    }

    @Test
    fun `a player 1 that fails every move loses, the exit code is still 0 and the log is valid`() {
        val exitCode: Int = runner(player1 = ThrowingBot()).run()

        assertEquals(MatchRunner.EXIT_OK, exitCode)
        assertTrue("result=loss" in Files.readString(directory.resolve(expectedName)))
        assertEquals(emptyList(), GameLogValidator(config).validate(Files.readString(directory.resolve(expectedName))))
    }

    @Test
    fun `a player 2 that fails every move loses, the exit code is still 0 and the log is valid`() {
        val exitCode: Int = runner(player1 = HandMadeBot(), player2 = ThrowingBot()).run()
        val text: String = Files.readString(directory.resolve(expectedName))

        assertEquals(MatchRunner.EXIT_OK, exitCode)
        assertTrue("result=win" in text, text)
        assertEquals(emptyList(), GameLogValidator(config).validate(text))
    }

    @Test
    fun `a bot that hangs forfeits and the match still ends at once`() {
        val rules: RulesConfig = config.copy(moveTimeLimit = HANG_LIMIT_MILLIS.milliseconds)
        val hanging = HangingBot(sleepMillis = HANG_SLEEP_MILLIS)

        val exitCode: Int = assertTimeoutPreemptively(
            Duration.ofSeconds(TIMEOUT_SECONDS),
            ThrowingSupplier { runner(rules = rules, player1 = hanging).run() },
        )

        assertEquals(MatchRunner.EXIT_OK, exitCode)
        assertTrue("result=loss" in Files.readString(directory.resolve(expectedName)))
    }

    @Test
    fun `an existing log of that name is not overwritten, the exit code is 1 and the error names the file`() {
        val existing: Path = directory.resolve(expectedName)

        Files.writeString(existing, "earlier game")

        val exitCode: Int = runner().run()

        assertEquals(MatchRunner.EXIT_LOG_EXISTS, exitCode)
        assertEquals("earlier game", Files.readString(existing))
        assertEquals(listOf(expectedName), fileNameList())
        assertTrue(expectedName in err.toString(Charsets.UTF_8), "the error names the file: $err")
    }

    @Test
    fun `a directory that does not exist gives the exit code 2 and an error, not a crash`() {
        val missing: Path = directory.resolve("no-such-directory")

        val exitCode: Int = runner(target = missing).run()

        assertEquals(MatchRunner.EXIT_LOG_FAILED, exitCode)
        assertTrue(err.toString(Charsets.UTF_8).isNotBlank())
        assertTrue(Files.notExists(missing))
    }

    private companion object {
        const val SEED_COUNT = 20
        const val SAME_SEED = 7
        const val STEP_MILLIS = 50L
        const val HANG_LIMIT_MILLIS = 50
        const val HANG_SLEEP_MILLIS = 60_000L
        const val TIMEOUT_SECONDS = 10L
    }
}
