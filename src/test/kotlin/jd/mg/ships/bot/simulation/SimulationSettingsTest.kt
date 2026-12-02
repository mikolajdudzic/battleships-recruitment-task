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
    fun `a positive integer is the seed count`() {
        assertEquals(250, SimulationSettings.seedCount("250"))
        assertEquals(1, SimulationSettings.seedCount("1"))
    }

    @Test
    fun `anything else is rejected, so a typo does not silently measure with the default`() {
        for (value in listOf("", "abc", "0", "-5", "10.5", " 20")) {
            assertFailsWith<IllegalArgumentException>(value) { SimulationSettings.seedCount(value) }
        }
    }
}
