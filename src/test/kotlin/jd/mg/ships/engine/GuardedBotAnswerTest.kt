package jd.mg.ships.engine

import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class GuardedBotAnswerTest {
    private val limit = RulesConfig.DEFAULT.moveTimeLimit

    private fun guardOf(bot: Bot) = GuardedBot(bot, limit, TestTimeSource())

    @Test
    fun `a bot that answers within the limit gives ShipChosen, ShotChosen and Done`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 10.milliseconds), limit, source)

        assertEquals(ThreeAnswers(ShipChosen(CHOSEN_SHIP), ShotChosen(CHOSEN_POSITION), Done), guard.callAll())
    }

    @Test
    fun `an Exception is Failed for all three calls`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 1.milliseconds, IllegalStateException("boom")), limit, source)

        assertEquals(ThreeAnswers(Failed, Failed, Failed), guard.callAll())
    }

    @Test
    fun `an Error is Failed for all three calls`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 1.milliseconds, AssertionError("fixture")), limit, source)

        assertEquals(ThreeAnswers(Failed, Failed, Failed), guard.callAll())
    }

    @Test
    fun `a StackOverflowError is Failed for all three calls`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 1.milliseconds, StackOverflowError()), limit, source)

        assertEquals(ThreeAnswers(Failed, Failed, Failed), guard.callAll())
    }

    @Test
    fun `an exception is Failed and the guard still works for the next call`() {
        val source = TestTimeSource()
        val guard = GuardedBot(TimedBot(source, 1.milliseconds, IllegalStateException()), limit, source)

        assertEquals(Failed, guard.chooseShot(ARG_POSITIONS))
        assertEquals(Failed, guard.chooseShot(ARG_POSITIONS))
    }

    @Test
    fun `null from placeShip is Failed`() {
        val guard = guardOf(NullReturningBot())

        assertEquals(Failed, guard.chooseShip(ARG_FLEET, ARG_SIZES))
    }

    @Test
    fun `null from chooseShot is Failed`() {
        val guard = guardOf(NullReturningBot())

        assertEquals(Failed, guard.chooseShot(ARG_POSITIONS))
    }

    @Test
    fun `a ShipPlacement built with a null field throws inside the bot and is Failed`() {
        val guard = guardOf(NullFieldBot())

        assertEquals(Failed, guard.chooseShip(ARG_FLEET, ARG_SIZES))
    }
}
