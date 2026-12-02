package jd.mg.ships.engine

import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import java.util.Collections
import java.util.concurrent.Callable
import java.util.concurrent.Future
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The bot guard: the only adapter from [bot] to [Player] and the only trust boundary (ADR 0004, 0005).
 *
 * - Each call runs on a daemon worker thread, one call of this bot at a time.
 * - Elapsed time is measured on the worker with [timeSource]; more than [moveTimeLimit] is [TimedOut],
 *   whatever the call returned or threw.
 * - The caller stops waiting after [moveTimeLimit] + [hangGrace] of real time: the answer is [TimedOut] and the
 *   call is abandoned. While an abandoned call still runs, later calls are answered [TimedOut] without starting work.
 *   The single worker thread is what prevents overlap; the flag only skips the wait.
 * - A `Throwable` thrown by the bot, or a `null` it returns, is [Failed].
 * - List arguments are fresh read-only copies.
 */
internal class GuardedBot(
    private val bot: Bot,
    private val moveTimeLimit: Duration,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val hangGrace: Duration = DEFAULT_HANG_GRACE,
) : Player,
    AutoCloseable {
    private val hardDeadline: Duration = moveTimeLimit + hangGrace
    private val worker: ThreadPoolExecutor = newWorker()

    /** True while the bot is inside a call. Not `Future.isDone`: a cancelled `Future` is done at once. */
    @Volatile
    private var botCallRunning: Boolean = false

    override fun chooseShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipAnswer {
        if (botCallRunning) return TimedOut

        val fleetCopy: List<ShipPlacement> = Collections.unmodifiableList(ownFleet.toList())
        val sizesCopy: List<Int> = Collections.unmodifiableList(remainingShipSizes.toList())
        val future: Future<ShipAnswer> = worker.submit(ShipCall(fleetCopy, sizesCopy))

        return if (hasFinished(future)) future.get() else TimedOut
    }

    override fun chooseShot(availablePositions: List<Position>): ShotAnswer {
        if (botCallRunning) return TimedOut

        val positionsCopy: List<Position> = Collections.unmodifiableList(availablePositions.toList())
        val future: Future<ShotAnswer> = worker.submit(ShotCall(positionsCopy))

        return if (hasFinished(future)) future.get() else TimedOut
    }

    override fun onShotResult(shot: Shot): ReportAnswer {
        if (botCallRunning) return TimedOut

        val future: Future<ReportAnswer> = worker.submit(ReportCall(shot))

        return if (hasFinished(future)) future.get() else TimedOut
    }

    /**
     * Ends the worker thread now: an abandoned call is interrupted (as a courtesy), never waited for. The caller of
     * the game closes the guard after it; the idle time-out of the worker is only a safety net. No call after this.
     */
    override fun close() {
        worker.shutdownNow()
    }

    /**
     * Waits for [future] up to the hard deadline in real time. On a timeout the call is cancelled; if that fails,
     * the worker finished just in time and its own measurement decides. An interrupt of the caller is not the
     * bot's fault, so it propagates with the flag restored (`Future.get` clears it).
     */
    private fun hasFinished(future: Future<*>): Boolean = try {
        future.get(hardDeadline.inWholeNanoseconds, TimeUnit.NANOSECONDS)
        true
    } catch (_: TimeoutException) {
        !future.cancel(true)
    } catch (interrupted: InterruptedException) {
        future.cancel(true)
        Thread.currentThread().interrupt()
        throw interrupted
    }

    private fun isLate(mark: TimeMark): Boolean = mark.elapsedNow() > moveTimeLimit

    /*
     * The three calls below run on the worker and classify their answer there, where the time was measured, so
     * a late answer never leaves the worker. They repeat a few lines because each has its own answer type.
     * A `null` is checked explicitly: a Java bot can return it despite the Kotlin signature.
     */

    @Suppress("TooGenericExceptionCaught") // the trust boundary: anything the bot throws is Failed
    private inner class ShipCall(val fleet: List<ShipPlacement>, val sizes: List<Int>) : Callable<ShipAnswer> {
        override fun call(): ShipAnswer {
            botCallRunning = true
            val mark: TimeMark = timeSource.markNow()
            val answer: ShipAnswer = try {
                val placement: ShipPlacement? = bot.placeShip(fleet, sizes)
                if (placement == null) Failed else ShipChosen(placement)
            } catch (_: Throwable) {
                Failed
            } finally {
                botCallRunning = false
            }

            if (isLate(mark)) return TimedOut

            return answer
        }
    }

    @Suppress("TooGenericExceptionCaught") // the trust boundary: anything the bot throws is Failed
    private inner class ShotCall(val positions: List<Position>) : Callable<ShotAnswer> {
        override fun call(): ShotAnswer {
            botCallRunning = true
            val mark: TimeMark = timeSource.markNow()
            val answer: ShotAnswer = try {
                val position: Position? = bot.chooseShot(positions)
                if (position == null) Failed else ShotChosen(position)
            } catch (_: Throwable) {
                Failed
            } finally {
                botCallRunning = false
            }

            if (isLate(mark)) return TimedOut

            return answer
        }
    }

    @Suppress("TooGenericExceptionCaught") // the trust boundary: anything the bot throws is Failed
    private inner class ReportCall(val shot: Shot) : Callable<ReportAnswer> {
        override fun call(): ReportAnswer {
            botCallRunning = true
            val mark: TimeMark = timeSource.markNow()
            val answer: ReportAnswer = try {
                bot.onShotResult(shot)
                Done
            } catch (_: Throwable) {
                Failed
            } finally {
                botCallRunning = false
            }

            if (isLate(mark)) return TimedOut

            return answer
        }
    }

    /** Daemon threads, so an abandoned call never keeps the JVM alive (ADR 0005). */
    private class DaemonThreadFactory(private val name: String) : ThreadFactory {
        override fun newThread(task: Runnable): Thread {
            val thread = Thread(task, name)

            thread.isDaemon = true
            return thread
        }
    }

    /**
     * One thread, one call at a time, so a later call never overlaps an abandoned one. A pool, not an own loop: it
     * clears the interrupt flag between tasks. The idle thread ends after a keep-alive, so a finished game leaves none.
     */
    private fun newWorker(): ThreadPoolExecutor {
        val threadFactory = DaemonThreadFactory("bot-guard-${bot.javaClass.simpleName.ifEmpty { bot.javaClass.name }}")
        val keepAliveMillis: Long = WORKER_KEEP_ALIVE.inWholeMilliseconds
        val executor =
            ThreadPoolExecutor(1, 1, keepAliveMillis, TimeUnit.MILLISECONDS, LinkedBlockingQueue(), threadFactory)

        executor.allowCoreThreadTimeOut(true)
        return executor
    }

    companion object {
        val DEFAULT_HANG_GRACE: Duration = 100.milliseconds
        private val WORKER_KEEP_ALIVE: Duration = 1.seconds
    }
}
