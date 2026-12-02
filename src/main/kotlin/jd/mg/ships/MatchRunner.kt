package jd.mg.ships

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.bot.TournamentBot
import jd.mg.ships.engine.Game
import jd.mg.ships.engine.GuardedBot
import jd.mg.ships.log.GameLogFileWriter
import jd.mg.ships.log.GameLogRecorder
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import java.io.IOException
import java.io.PrintStream
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Path
import java.time.Clock
import kotlin.random.Random

/**
 * Plays one match and writes its log to [directory] (plan step 6, spec 8, D8).
 *
 * [player1] is our bot ([TournamentBot] by default) and [player2] the baseline opponent ([RandomBot] by default)
 * (spec 4); both are built by the caller, one instance per match, and are wrapped in guards that this class closes
 * when the match ends, however it ends. [TournamentBot] has the board of ADR 0002 and ignores the board of [config].
 * Every random choice (the default bots and the first shooter) comes from [random], so a seed repeats a match.
 */
@Suppress("LongParameterList") // every parameter but the directory has a default; `main` injects nothing
internal class MatchRunner(
    private val directory: Path,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val random: Random = Random.Default,
    private val config: RulesConfig = RulesConfig.DEFAULT,
    private val player1: Bot = TournamentBot(random),
    private val player2: Bot = RandomBot(config, random),
    private val out: PrintStream = System.out,
    private val err: PrintStream = System.err,
) {
    /**
     * Plays the match, prints the path of the log on [out] and returns the exit code:
     * - [EXIT_OK] for every played match, whoever wins or forfeits (D8);
     * - [EXIT_LOG_EXISTS] when the log file already exists, which is reported on [err] (D8);
     * - [EXIT_LOG_FAILED] when the log cannot be written for another reason (a missing directory, a full disk),
     *   which is reported on [err].
     */
    fun run(): Int {
        val recorder = GameLogRecorder(clock)

        play(recorder)
        return writeLog(recorder)
    }

    /** Plays the game into [recorder] and closes both guards afterwards, whether the game ends or throws. */
    private fun play(recorder: GameLogRecorder) {
        val guard1 = GuardedBot(player1, config.moveTimeLimit)
        val guard2 = GuardedBot(player2, config.moveTimeLimit)

        try {
            Game(config, guard1, guard2, random, recorder).play()
        } finally {
            guard1.close()
            guard2.close()
        }
    }

    private fun writeLog(recorder: GameLogRecorder): Int = try {
        val path: Path = GameLogFileWriter(directory).write(recorder)

        out.println("Log written to $path")
        EXIT_OK
    } catch (e: FileAlreadyExistsException) {
        err.println("The log already exists and is kept as it is: ${e.file}")
        EXIT_LOG_EXISTS
    } catch (e: IOException) {
        err.println("The log cannot be written to $directory: $e")
        EXIT_LOG_FAILED
    }

    companion object {
        const val EXIT_OK = 0
        const val EXIT_LOG_EXISTS = 1
        const val EXIT_LOG_FAILED = 2
    }
}
