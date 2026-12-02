package jd.mg.ships.bot.simulation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The statistics of paired differences, on small lists computed by hand. */
class PairedStatisticsTest {
    private val delta = 1e-4

    @Test
    fun `mean, sample standard deviation, standard error and z of 5 1 1 1`() {
        // mean 8 / 4 = 2; deviations 3, -1, -1, -1; squares 9 + 1 + 1 + 1 = 12; variance 12 / 3 = 4; sd 2;
        // SE 2 / sqrt(4) = 1; z = 2.
        val statistics = PairedStatistics(listOf(5, 1, 1, 1))

        assertEquals(4, statistics.count)
        assertEquals(2.0, statistics.mean, delta)
        assertEquals(2.0, statistics.standardDeviation, delta)
        assertEquals(1.0, statistics.standardError, delta)
        assertEquals(2.0, statistics.z, delta)
    }

    @Test
    fun `the standard deviation is the sample one, dividing by n minus 1, of 2 4 6`() {
        // mean 4; deviations -2, 0, 2; squares 8; variance 8 / 2 = 4 (the population one would be 8 / 3); sd 2;
        // SE 2 / sqrt(3) = 1.1547; z = 4 / 1.1547 = 3.4641.
        val statistics = PairedStatistics(listOf(2, 4, 6))

        assertEquals(4.0, statistics.mean, delta)
        assertEquals(2.0, statistics.standardDeviation, delta)
        assertEquals(1.1547, statistics.standardError, delta)
        assertEquals(3.4641, statistics.z, delta)
    }

    @Test
    fun `differences of both signs, 3 and -1`() {
        // mean 1; deviations 2, -2; squares 8; variance 8 / 1; sd 2.8284; SE 2.8284 / sqrt(2) = 2; z = 0.5.
        val statistics = PairedStatistics(listOf(3, -1))

        assertEquals(1.0, statistics.mean, delta)
        assertEquals(2.8284, statistics.standardDeviation, delta)
        assertEquals(2.0, statistics.standardError, delta)
        assertEquals(0.5, statistics.z, delta)
    }

    @Test
    fun `a mean of exactly two standard errors is not better, the rule is strictly more than two`() {
        val positive = PairedStatistics(listOf(5, 1, 1, 1))
        val negative = PairedStatistics(listOf(-5, -1, -1, -1))

        assertFalse(positive.isAHidingBetter())
        assertFalse(positive.isBHidingBetter())
        assertEquals(Verdict.NO_SIGNIFICANT_DIFFERENCE, positive.verdict())
        assertFalse(negative.isAHidingBetter())
        assertFalse(negative.isBHidingBetter())
        assertEquals(Verdict.NO_SIGNIFICANT_DIFFERENCE, negative.verdict())
    }

    @Test
    fun `a positive mean above two standard errors says A hides better`() {
        // 5 1 1 2: mean 2.25; squares 7.5625 + 1.5625 + 1.5625 + 0.0625 = 10.75; variance 3.5833; sd 1.8930;
        // SE 0.9465; z = 2.3773.
        val statistics = PairedStatistics(listOf(5, 1, 1, 2))

        assertEquals(2.3773, statistics.z, delta)
        assertTrue(statistics.isAHidingBetter())
        assertFalse(statistics.isBHidingBetter())
        assertEquals(Verdict.A_HIDES_BETTER, statistics.verdict())
    }

    @Test
    fun `a negative mean below minus two standard errors says B hides better, and never better`() {
        val statistics = PairedStatistics(listOf(-5, -1, -1, -2))

        assertEquals(-2.3773, statistics.z, delta)
        assertFalse(statistics.isAHidingBetter())
        assertTrue(statistics.isBHidingBetter())
        assertEquals(Verdict.B_HIDES_BETTER, statistics.verdict())
    }

    @Test
    fun `a mean within two standard errors says nothing, whatever its sign`() {
        for (differenceList in listOf(listOf(3, -1), listOf(-3, 1))) {
            val statistics = PairedStatistics(differenceList)

            assertFalse(statistics.isAHidingBetter())
            assertFalse(statistics.isBHidingBetter())
            assertEquals(Verdict.NO_SIGNIFICANT_DIFFERENCE, statistics.verdict())
        }
    }

    @Test
    fun `all differences 0 give a mean, an error and a z of 0, and no verdict`() {
        val statistics = PairedStatistics(listOf(0, 0, 0))

        assertEquals(0.0, statistics.mean)
        assertEquals(0.0, statistics.standardDeviation)
        assertEquals(0.0, statistics.standardError)
        assertEquals(0.0, statistics.z)
        assertFalse(statistics.isAHidingBetter())
        assertFalse(statistics.isBHidingBetter())
        assertEquals(Verdict.NO_SIGNIFICANT_DIFFERENCE, statistics.verdict())
    }

    @Test
    fun `the same non-zero difference everywhere has an error of 0 and a finite z at the limit`() {
        val positive = PairedStatistics(listOf(3, 3, 3))
        val negative = PairedStatistics(listOf(-3, -3))

        assertEquals(0.0, positive.standardError)
        assertEquals(PairedStatistics.Z_LIMIT, positive.z)
        assertTrue(positive.isAHidingBetter())
        assertEquals(-PairedStatistics.Z_LIMIT, negative.z)
        assertTrue(negative.isBHidingBetter())
        assertTrue(positive.z.isFinite() && negative.z.isFinite())
    }

    @Test
    fun `fewer than two differences are rejected, there is no sample standard deviation`() {
        assertFailsWith<IllegalArgumentException> { PairedStatistics(emptyList()) }
        assertFailsWith<IllegalArgumentException> { PairedStatistics(listOf(4)) }
    }
}
