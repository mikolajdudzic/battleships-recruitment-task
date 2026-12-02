package jd.mg.ships.engine

import jd.mg.ships.rules.RulesConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.TestTimeSource

/** ADR 0005: every bot call runs on a daemon worker thread, one call at a time. */
class GuardedBotWorkerTest {
    private val workerEndWaitMillis = 5000L
    private val limit = RulesConfig.DEFAULT.moveTimeLimit

    @Test
    fun `the bot call runs on a thread other than the caller's`() {
        val bot = ProbeBot()
        val guard = GuardedBot(bot, limit, TestTimeSource())

        guard.callAll()

        assertEquals(3, bot.threadList.size)
        assertTrue(bot.threadList.none { it === Thread.currentThread() })
    }

    @Test
    fun `the worker is a daemon thread`() {
        val bot = ProbeBot()
        val guard = GuardedBot(bot, limit, TestTimeSource())

        guard.callAll()

        assertTrue(bot.threadList.all { it.isDaemon })
    }

    @Test
    fun `close ends the worker thread`() {
        val bot = ProbeBot()
        val guard = GuardedBot(bot, limit, TestTimeSource())
        guard.callAll()
        val worker: Thread = bot.threadList.first()

        guard.close()
        worker.join(workerEndWaitMillis)

        assertFalse(worker.isAlive, "the worker thread must end after close")
    }

    @Test
    fun `calls never overlap`() {
        val bot = ProbeBot()
        val guard = GuardedBot(bot, limit, TestTimeSource())

        repeat(50) { guard.callAll() }

        assertEquals(150, bot.threadList.size)
        assertEquals(1, bot.maxConcurrentCalls)
    }

    @Test
    fun `a bot that leaves its thread's interrupt flag set does not break the next call`() {
        val bot = ProbeBot(interruptFirstCall = true)
        val guard = GuardedBot(bot, limit, TestTimeSource())

        val first = guard.chooseShot(ARG_POSITIONS)
        val second = guard.chooseShot(ARG_POSITIONS)
        val third = guard.chooseShip(ARG_FLEET, ARG_SIZES)

        assertEquals(ShotChosen(CHOSEN_POSITION), first)
        assertEquals(ShotChosen(CHOSEN_POSITION), second)
        assertEquals(ShipChosen(CHOSEN_SHIP), third)
        assertFalse(bot.interruptedOnEntryList[1], "the next call must not start with the flag set")
        assertFalse(bot.interruptedOnEntryList[2], "the next call must not start with the flag set")
    }

    @Test
    fun `a bot that interrupts its own thread does not set the caller's interrupt flag`() {
        val guard = GuardedBot(ProbeBot(interruptFirstCall = true), limit, TestTimeSource())

        guard.callAll()

        assertFalse(Thread.currentThread().isInterrupted)
    }
}
