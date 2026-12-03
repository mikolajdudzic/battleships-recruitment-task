package jd.mg.ships.engine

import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

internal val CHOSEN_SHIP = ship(2, 0, 0)
internal val CHOSEN_POSITION = pos(1, 1)
internal val LATE_SHIP = ship(3, 5, 5)
internal val LATE_POSITION = pos(7, 7)
internal val REPORTED_SHOT = Shot(pos(1, 0), ShotResult.MISS)

internal val ARG_FLEET = listOf(ship(2, 0, 0), ship(2, 2, 1))
internal val ARG_SIZES = listOf(2, 2)
internal val ARG_POSITIONS = SMALL_BOARD

/** The three answers of one guard, one per call kind. */
internal data class ThreeAnswers(val ship: ShipAnswer, val shot: ShotAnswer, val report: ReportAnswer)

internal fun GuardedBot.callAll() = ThreeAnswers(
    chooseShip(ARG_FLEET, ARG_SIZES),
    chooseShot(ARG_POSITIONS),
    onShotResult(REPORTED_SHOT),
)

/** Advances [source] by [takes] in every call, then throws [failure] if set, else answers validly. */
internal class TimedBot(
    private val source: TestTimeSource,
    private val takes: Duration,
    private val failure: Throwable? = null,
) : Bot {
    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        spend()
        return CHOSEN_SHIP
    }

    override fun chooseShot(availablePositions: List<Position>): Position {
        spend()
        return CHOSEN_POSITION
    }

    override fun onShotResult(shot: Shot) = spend()

    private fun spend() {
        source += takes
        if (failure != null) throw failure
    }
}

/** Its first call takes 501 ms and answers with the LATE values; every later call is instant with the CHOSEN values. */
internal class SlowFirstBot(private val source: TestTimeSource) : Bot {
    private var calls = 0

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement =
        if (isFirstCall()) LATE_SHIP else CHOSEN_SHIP

    override fun chooseShot(availablePositions: List<Position>): Position =
        if (isFirstCall()) LATE_POSITION else CHOSEN_POSITION

    override fun onShotResult(shot: Shot) {
        isFirstCall()
    }

    private fun isFirstCall(): Boolean {
        calls++
        if (calls == 1) source += 501.milliseconds
        return calls == 1
    }
}

/** Answers validly and keeps what it was given, both the references and a copy of their content at call time. */
internal class RecordingBot : Bot {
    var fleetRef: List<ShipPlacement>? = null
    var sizesRef: List<Int>? = null
    var positionsRef: List<Position>? = null
    var fleetCopy: List<ShipPlacement>? = null
    var sizesCopy: List<Int>? = null
    var positionsCopy: List<Position>? = null
    var shotSeen: Shot? = null

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        fleetRef = ownFleet
        sizesRef = remainingShipSizes
        fleetCopy = ownFleet.toList()
        sizesCopy = remainingShipSizes.toList()
        return CHOSEN_SHIP
    }

    override fun chooseShot(availablePositions: List<Position>): Position {
        positionsRef = availablePositions
        positionsCopy = availablePositions.toList()
        return CHOSEN_POSITION
    }

    override fun onShotResult(shot: Shot) {
        shotSeen = shot
    }
}

internal enum class Target { FLEET, SIZES, POSITIONS }

/** Tries to change the argument named by [target] through a cast to `MutableList`, then answers validly. */
internal class MutatingBot(private val target: Target) : Bot {
    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        if (target == Target.FLEET) (ownFleet as MutableList<ShipPlacement>).add(LATE_SHIP)
        if (target == Target.SIZES) (remainingShipSizes as MutableList<Int>).clear()
        return CHOSEN_SHIP
    }

    override fun chooseShot(availablePositions: List<Position>): Position {
        if (target == Target.POSITIONS) (availablePositions as MutableList<Position>).clear()
        return CHOSEN_POSITION
    }
}

/**
 * Answers validly and records the thread of each call, how many calls were inside it at once, and whether the
 * thread's interrupt flag was set on entry. With [interruptFirstCall] it leaves the flag set after its first call.
 */
internal class ProbeBot(private val interruptFirstCall: Boolean = false) : Bot {
    val threadList = CopyOnWriteArrayList<Thread>()
    val interruptedOnEntryList = CopyOnWriteArrayList<Boolean>()
    private val active = AtomicInteger()
    private val maxActive = AtomicInteger()

    val maxConcurrentCalls: Int get() = maxActive.get()

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        probe()
        return CHOSEN_SHIP
    }

    override fun chooseShot(availablePositions: List<Position>): Position {
        probe()
        return CHOSEN_POSITION
    }

    override fun onShotResult(shot: Shot) = probe()

    private fun probe() {
        val now: Int = active.incrementAndGet()
        maxActive.updateAndGet { maxOf(it, now) }
        threadList.add(Thread.currentThread())
        interruptedOnEntryList.add(Thread.currentThread().isInterrupted)
        Thread.yield()
        if (interruptFirstCall && threadList.size == 1) Thread.currentThread().interrupt()
        active.decrementAndGet()
    }
}

/**
 * The first [hangCalls] calls block on [release], ignoring interrupts, and then answer with the LATE values;
 * every later call answers at once with the CHOSEN values. [entered] opens when the first call is inside.
 */
internal class HangBot(private val release: CountDownLatch, private val hangCalls: Int = 1) : Bot {
    val entered = CountDownLatch(1)
    private val calls = AtomicInteger()
    private val active = AtomicInteger()
    private val maxActive = AtomicInteger()

    val callCount: Int get() = calls.get()
    val maxConcurrentCalls: Int get() = maxActive.get()

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement =
        if (enter()) LATE_SHIP else CHOSEN_SHIP

    override fun chooseShot(availablePositions: List<Position>): Position =
        if (enter()) LATE_POSITION else CHOSEN_POSITION

    override fun onShotResult(shot: Shot) {
        enter()
    }

    /** Returns true if this call hung and has been released. */
    private fun enter(): Boolean {
        val number: Int = calls.incrementAndGet()
        val now: Int = active.incrementAndGet()
        maxActive.updateAndGet { maxOf(it, now) }
        entered.countDown()
        val hung: Boolean = number <= hangCalls
        if (hung) awaitUninterruptibly()
        active.decrementAndGet()
        return hung
    }

    private fun awaitUninterruptibly() {
        while (release.count > 0) {
            try {
                release.await()
            } catch (_: InterruptedException) {
                // an abandoned call is interrupted as a courtesy; this bot ignores it on purpose
            }
        }
    }
}
