package jd.mg.ships

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import java.io.PrintStream
import java.nio.file.Path
import java.time.Clock
import kotlin.random.Random

/**
 * Plays one match and writes its log to [directory] (plan step 6, spec 8, D8).
 *
 * [player1] is our bot and [player2] the baseline opponent (spec 4); both are built by the caller, one instance
 * per match, and are wrapped in guards that this class closes when the match ends, however it ends.
 * Every random choice (the default bots and the first shooter) comes from [random], so a seed repeats a match.
 */
internal class MatchRunner(
    private val directory: Path,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val random: Random = Random.Default,
    private val config: RulesConfig = RulesConfig.DEFAULT,
    private val player1: Bot = RandomBot(config, random),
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
    fun run(): Int = TODO()

    companion object {
        const val EXIT_OK = 0
        const val EXIT_LOG_EXISTS = 1
        const val EXIT_LOG_FAILED = 2
    }
}
