package jd.mg.ships.engine

import jd.mg.ships.rules.RulesConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

/** The 500 ms boundary of spec 6, driven by a [TestTimeSource] that the fake bot advances: no sleeps. */
class GuardedBotTimingTest {
    private val limit = RulesConfig.DEFAULT.moveTimeLimit

    @Test
    fun `exactly the limit is allowed for all three calls`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 500.milliseconds), limit, source)

        assertEquals(ThreeAnswers(ShipChosen(CHOSEN_SHIP), ShotChosen(CHOSEN_POSITION), Done), guard.callAll())
    }

    @Test
    fun `one millisecond over the limit is TimedOut for all three calls although the answer is valid`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 501.milliseconds), limit, source)

        assertEquals(ThreeAnswers(TimedOut, TimedOut, TimedOut), guard.callAll())
    }

    @Test
    fun `an exception after exactly the limit is Failed`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 500.milliseconds, IllegalStateException()), limit, source)

        assertEquals(ThreeAnswers(Failed, Failed, Failed), guard.callAll())
    }

    @Test
    fun `an exception after the limit is TimedOut, the time rule wins`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 501.milliseconds, IllegalStateException()), limit, source)

        assertEquals(ThreeAnswers(TimedOut, TimedOut, TimedOut), guard.callAll())
    }

    @Test
    fun `an Error after the limit is TimedOut, the time rule wins`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 501.milliseconds, AssertionError()), limit, source)

        assertEquals(ThreeAnswers(TimedOut, TimedOut, TimedOut), guard.callAll())
    }

    @Test
    fun `time that passes outside the bot call is not charged to the bot`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 300.milliseconds), limit, source)

        source += 400.milliseconds

        assertEquals(ShotChosen(CHOSEN_POSITION), guard.chooseShot(ARG_POSITIONS))
    }

    @Test
    fun `each call is timed on its own, so two calls of 300 ms are both fine`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 300.milliseconds), limit, source)

        assertEquals(ShotChosen(CHOSEN_POSITION), guard.chooseShot(ARG_POSITIONS))
        assertEquals(ShotChosen(CHOSEN_POSITION), guard.chooseShot(ARG_POSITIONS))
    }

    @Test
    fun `a late answer is discarded and never leaks into the next call`() {
        val source = TestTimeSource()
        val guard = GuardedBot(SlowFirstBot(source), limit, source)

        assertEquals(TimedOut, guard.chooseShot(ARG_POSITIONS))
        assertEquals(ShotChosen(CHOSEN_POSITION), guard.chooseShot(ARG_POSITIONS))
    }

    @Test
    fun `a late ship answer is discarded and never leaks into the next call`() {
        val source = TestTimeSource()
        val guard = GuardedBot(SlowFirstBot(source), limit, source)

        assertEquals(TimedOut, guard.chooseShip(ARG_FLEET, ARG_SIZES))
        assertEquals(ShipChosen(CHOSEN_SHIP), guard.chooseShip(ARG_FLEET, ARG_SIZES))
    }
}
