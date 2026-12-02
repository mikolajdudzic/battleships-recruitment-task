package jd.mg.ships.engine

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlin.time.TimedValue
import kotlin.time.measureTimedValue

/**
 * Real-time tests of the hard deadline (spec 6, ADR 0005): short limits, a latch instead of a sleep, the latch
 * released in `finally` so no test leaves a thread blocked.
 */
class GuardedBotHangTest {
    private val limit = 100.milliseconds
    private val grace = 100.milliseconds
    private val generousBound = 2.seconds
    private val spinBound = 10.seconds
    private val interruptTestLimit = 10.seconds

    private fun guardOf(bot: HangBot) = GuardedBot(bot, limit, TimeSource.Monotonic, grace)

    /**
     * Calls `chooseShot` until the guard stops answering [TimedOut] without reaching the bot. A bot-side latch opens
     * before the worker marks its call done, so "the late call has returned" is only visible through the guard.
     */
    private fun chooseShotWhenWorkerIsFree(guard: GuardedBot): ShotAnswer {
        val deadline = TimeSource.Monotonic.markNow() + spinBound
        var answer: ShotAnswer = guard.chooseShot(ARG_POSITIONS)
        while (answer == TimedOut && deadline.hasNotPassedNow()) {
            Thread.yield()
            answer = guard.chooseShot(ARG_POSITIONS)
        }
        return answer
    }

    @Test
    fun `a chooseShot that never returns is TimedOut within the limit plus the grace`() {
        val release = CountDownLatch(1)
        val bot = HangBot(release)
        try {
            val start = TimeSource.Monotonic.markNow()

            val answer = guardOf(bot).chooseShot(ARG_POSITIONS)

            assertEquals(TimedOut, answer)
            assertTrue(start.elapsedNow() < generousBound, "the caller waited ${start.elapsedNow()}")
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `a chooseShip that never returns is TimedOut within the limit plus the grace`() {
        val release = CountDownLatch(1)
        val bot = HangBot(release)
        try {
            val start = TimeSource.Monotonic.markNow()

            val answer = guardOf(bot).chooseShip(ARG_FLEET, ARG_SIZES)

            assertEquals(TimedOut, answer)
            assertTrue(start.elapsedNow() < generousBound, "the caller waited ${start.elapsedNow()}")
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `an onShotResult that never returns is TimedOut within the limit plus the grace`() {
        val release = CountDownLatch(1)
        val bot = HangBot(release)
        try {
            val start = TimeSource.Monotonic.markNow()

            val answer = guardOf(bot).onShotResult(REPORTED_SHOT)

            assertEquals(TimedOut, answer)
            assertTrue(start.elapsedNow() < generousBound, "the caller waited ${start.elapsedNow()}")
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `while the abandoned call still runs every later call is TimedOut without reaching the bot`() {
        val release = CountDownLatch(1)
        val bot = HangBot(release)
        try {
            val guard = guardOf(bot)
            assertEquals(TimedOut, guard.chooseShot(ARG_POSITIONS))
            assertTrue(bot.entered.await(5, TimeUnit.SECONDS))
            assertEquals(1, bot.callCount)

            // Three calls that queued behind the hung one would each wait out the deadline (about 600 ms).
            val later: TimedValue<ThreeAnswers> = measureTimedValue { guard.callAll() }

            assertEquals(ThreeAnswers(TimedOut, TimedOut, TimedOut), later.value)
            assertEquals(1, bot.callCount)
            assertTrue(later.duration < limit, "later calls must answer at once, took ${later.duration}")
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `after the abandoned call has returned the guard reaches the bot again`() {
        val release = CountDownLatch(1)
        val bot = HangBot(release)
        try {
            val guard = guardOf(bot)
            assertEquals(TimedOut, guard.chooseShot(ARG_POSITIONS))
            assertEquals(TimedOut, guard.chooseShot(ARG_POSITIONS))
            assertEquals(1, bot.callCount)

            release.countDown()
            val answer = chooseShotWhenWorkerIsFree(guard)

            assertEquals(ShotChosen(CHOSEN_POSITION), answer)
            assertEquals(2, bot.callCount)
            assertEquals(ThreeAnswers(ShipChosen(CHOSEN_SHIP), ShotChosen(CHOSEN_POSITION), Done), guard.callAll())
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `the late answer of the abandoned call never reaches a later call`() {
        val release = CountDownLatch(1)
        val bot = HangBot(release)
        try {
            val guard = guardOf(bot)
            assertEquals(TimedOut, guard.chooseShot(ARG_POSITIONS))

            release.countDown()
            val answer = chooseShotWhenWorkerIsFree(guard)

            assertEquals(ShotChosen(CHOSEN_POSITION), answer)
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `the abandoned call and the later call never overlap in the bot`() {
        val release = CountDownLatch(1)
        val bot = HangBot(release)
        try {
            val guard = guardOf(bot)
            assertEquals(TimedOut, guard.chooseShot(ARG_POSITIONS))
            guard.callAll()

            release.countDown()
            chooseShotWhenWorkerIsFree(guard)

            assertEquals(1, bot.maxConcurrentCalls)
        } finally {
            release.countDown()
        }
    }

    @Test
    fun `an interrupted caller gets InterruptedException with the flag restored, not Failed`() {
        val release = CountDownLatch(1)
        val bot = HangBot(release)
        val caller = Thread.currentThread()
        val interrupter = Thread {
            if (bot.entered.await(5, TimeUnit.SECONDS)) caller.interrupt()
        }
        try {
            interrupter.start()

            // A long limit, so the interrupt always arrives before the deadline, however loaded the machine is.
            val guard = GuardedBot(bot, interruptTestLimit, TimeSource.Monotonic, grace)

            assertFailsWith<InterruptedException> { guard.chooseShot(ARG_POSITIONS) }

            assertTrue(Thread.interrupted(), "the interrupt flag must be restored")
        } finally {
            Thread.interrupted()
            release.countDown()
            interrupter.join(5000)
        }
    }
}
