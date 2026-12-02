package jd.mg.ships.engine

import jd.mg.ships.rules.RulesConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.time.TestTimeSource

/** Spec 6: the bot gets fresh read-only copies of its lists. */
class GuardedBotArgumentTest {
    private val limit = RulesConfig.DEFAULT.moveTimeLimit

    private fun guardOf(bot: RecordingBot) = GuardedBot(bot, limit, TestTimeSource())

    @Test
    fun `chooseShip passes lists with equal content`() {
        val bot = RecordingBot()

        guardOf(bot).chooseShip(ARG_FLEET.toMutableList(), ARG_SIZES.toMutableList())

        assertEquals(ARG_FLEET, bot.fleetCopy)
        assertEquals(ARG_SIZES, bot.sizesCopy)
    }

    @Test
    fun `chooseShot passes a list with equal content in the given order`() {
        val bot = RecordingBot()

        guardOf(bot).chooseShot(ARG_POSITIONS.toMutableList())

        assertEquals(ARG_POSITIONS, bot.positionsCopy)
    }

    @Test
    fun `the lists are copies, not the engine's own objects`() {
        val bot = RecordingBot()
        val fleet = ARG_FLEET.toMutableList()
        val sizes = ARG_SIZES.toMutableList()
        val positions = ARG_POSITIONS.toMutableList()
        val guard = guardOf(bot)

        guard.chooseShip(fleet, sizes)
        guard.chooseShot(positions)

        assertNotSame(fleet, bot.fleetRef)
        assertNotSame(sizes, bot.sizesRef)
        assertNotSame(positions, bot.positionsRef)
    }

    @Test
    fun `changing the engine's lists after the call does not change what the bot saw`() {
        val bot = RecordingBot()
        val fleet = ARG_FLEET.toMutableList()
        val sizes = ARG_SIZES.toMutableList()
        val positions = ARG_POSITIONS.toMutableList()
        val guard = guardOf(bot)

        guard.chooseShip(fleet, sizes)
        guard.chooseShot(positions)
        fleet.clear()
        sizes.add(5)
        positions.removeAt(0)

        assertEquals(ARG_FLEET, bot.fleetRef)
        assertEquals(ARG_SIZES, bot.sizesRef)
        assertEquals(ARG_POSITIONS, bot.positionsRef)
    }

    @Test
    fun `onShotResult passes the shot unchanged`() {
        val bot = RecordingBot()

        guardOf(bot).onShotResult(REPORTED_SHOT)

        assertEquals(REPORTED_SHOT, bot.shotSeen)
    }

    @Test
    fun `a bot that adds to ownFleet gets UnsupportedOperationException, so Failed, and the original is unchanged`() {
        val fleet = ARG_FLEET.toMutableList()
        val guard = GuardedBot(MutatingBot(Target.FLEET), limit, TestTimeSource())

        assertEquals(Failed, guard.chooseShip(fleet, ARG_SIZES.toMutableList()))
        assertEquals(ARG_FLEET, fleet)
    }

    @Test
    fun `a bot that clears remainingShipSizes is Failed and the original is unchanged`() {
        val sizes = ARG_SIZES.toMutableList()
        val guard = GuardedBot(MutatingBot(Target.SIZES), limit, TestTimeSource())

        assertEquals(Failed, guard.chooseShip(ARG_FLEET.toMutableList(), sizes))
        assertEquals(ARG_SIZES, sizes)
    }

    @Test
    fun `a bot that clears availablePositions is Failed and the original is unchanged`() {
        val positions = ARG_POSITIONS.toMutableList()
        val guard = GuardedBot(MutatingBot(Target.POSITIONS), limit, TestTimeSource())

        assertEquals(Failed, guard.chooseShot(positions))
        assertEquals(ARG_POSITIONS, positions)
    }
}
