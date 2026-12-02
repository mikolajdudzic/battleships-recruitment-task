package jd.mg.ships.engine

import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * The bot guard: the only adapter from [bot] to [Player] and the only trust boundary (ADR 0004, 0005).
 *
 * - Each call runs on a daemon worker thread, one call of this bot at a time.
 * - Elapsed time is measured on the worker with [timeSource]; more than [moveTimeLimit] is [TimedOut],
 *   whatever the call returned or threw.
 * - The caller stops waiting after [moveTimeLimit] + [hangGrace] of real time: the answer is [TimedOut] and the
 *   call is abandoned. While an abandoned call still runs, later calls are answered [TimedOut] without starting work.
 * - A `Throwable` thrown by the bot, or a `null` it returns, is [Failed].
 * - List arguments are fresh read-only copies.
 */
@Suppress("UnusedPrivateProperty") // API skeleton: the logic that uses the properties follows the red tests
internal class GuardedBot(
    private val bot: Bot,
    private val moveTimeLimit: Duration,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val hangGrace: Duration = DEFAULT_HANG_GRACE,
) : Player {
    override fun chooseShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipAnswer = TODO()

    override fun chooseShot(availablePositions: List<Position>): ShotAnswer = TODO()

    override fun onShotResult(shot: Shot): ReportAnswer = TODO()

    companion object {
        val DEFAULT_HANG_GRACE: Duration = 100.milliseconds
    }
}
