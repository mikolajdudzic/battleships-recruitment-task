package jd.mg.ships.bot.simulation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SimulationSettingsTest {
    @Test
    fun `an unset property gives the default of 1000 seeds, enough for a real measurement`() {
        assertEquals(1000, SimulationSettings.DEFAULT_SEED_COUNT)
        assertEquals(1000, SimulationSettings.seedCount(null))
    }

    @Test
    fun `an integer of at least 2 is the seed count`() {
        assertEquals(250, SimulationSettings.seedCount("250"))
        assertEquals(2, SimulationSettings.seedCount("2"))
    }

    @Test
    fun `anything else is rejected, 1 too (a paired statistic needs two seeds), so a typo does not use the default`() {
        for (value in listOf("", "abc", "0", "1", "-5", "10.5", " 20")) {
            assertFailsWith<IllegalArgumentException>(value) { SimulationSettings.seedCount(value) }
        }
    }
}
