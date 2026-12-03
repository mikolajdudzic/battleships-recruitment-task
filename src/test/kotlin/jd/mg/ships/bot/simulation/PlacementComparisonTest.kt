package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The paired measurement of ADR 0006: the arithmetic, the pairing, the determinism and a calibration. */
class PlacementComparisonTest {
    private val config: RulesConfig = RulesConfig.DEFAULT
    private val comparison = PlacementComparison(config)
    private val delta = 1e-4

    @Test
    fun `a result holds the per seed differences and the means, computed by hand`() {
        // A needs 6 2 2 3 shots and B needs 1 1 1 1: differences 5 1 1 2, as in PairedStatisticsTest.
        val result = ComparisonResult("A", "B", 0 until 4, listOf(6, 2, 2, 3), listOf(1, 1, 1, 1))

        assertEquals(listOf(5, 1, 1, 2), result.differenceList)
        assertEquals(3.25, result.meanA, delta)
        assertEquals(1.0, result.meanB, delta)
        assertEquals(2.25, result.statistics.mean, delta)
        assertEquals(2.3772, result.statistics.z, delta)
    }

    @Test
    fun `a result needs one count per seed for both sources`() {
        assertFailsWith<IllegalArgumentException> {
            ComparisonResult("A", "B", 0 until 4, listOf(1, 2, 3), listOf(1, 2, 3))
        }
        assertFailsWith<IllegalArgumentException> {
            ComparisonResult("A", "B", 0 until 3, listOf(1, 2, 3), listOf(1, 2))
        }
    }

    @Test
    fun `the table has a header and a row per result with n, both means, the difference, SE, z and the verdict`() {
        val better = ComparisonResult("edge", "uniform", 0 until 4, listOf(6, 2, 2, 3), listOf(1, 1, 1, 1))
        val none = ComparisonResult("uniform", "shifted", 0 until 4, listOf(6, 2, 2, 2), listOf(1, 1, 1, 1))
        val lineList: List<String> = ComparisonReport.table(listOf(better, none)).lines().filter { it.isNotBlank() }

        assertEquals(3, lineList.size)
        assertTrue(lineList[0].contains("mean A") && lineList[0].contains("SE") && lineList[0].contains("verdict"))
        assertTrue(lineList[1].startsWith("edge vs uniform"), lineList[1])
        for (text in listOf("4", "3.25", "1.00", "2.25", "0.95", "2.38", "A hides better than B")) {
            assertTrue(lineList[1].contains(text), "$text in ${lineList[1]}")
        }
        assertTrue(lineList[2].startsWith("uniform vs shifted"), lineList[2])
        assertTrue(lineList[2].contains("no significant difference"), lineList[2])
    }

    @Test
    fun `the table says B hides better when the difference is negative`() {
        val result = ComparisonResult("a", "b", 0 until 4, listOf(1, 1, 1, 1), listOf(6, 2, 2, 3))

        assertTrue(ComparisonReport.table(listOf(result)).contains("B hides better than A"))
    }

    @Test
    fun `a source against itself has a difference of 0 on every seed, an error of 0 and a finite z`() {
        val fixed: List<ShipPlacement> = PlannerPlacementSource.fleetList(config, 0)
        val source = PlacementSource { _, _ -> fixed }
        val result: ComparisonResult = comparison.compare("fixed", source, "fixed", source, 0 until SEED_COUNT)

        assertEquals(List(SEED_COUNT) { 0 }, result.differenceList)
        assertEquals(0.0, result.statistics.mean)
        assertEquals(0.0, result.statistics.standardError)
        assertEquals(0.0, result.statistics.z)
        assertTrue(result.statistics.z.isFinite())
        assertFalse(result.statistics.isAHidingBetter())
        assertEquals(Verdict.NO_SIGNIFICANT_DIFFERENCE, result.statistics.verdict())
    }

    @Test
    fun `the same seeds give the same result`() {
        val first: ComparisonResult = compareEdgeToUniform(0 until SEED_COUNT)
        val second: ComparisonResult = compareEdgeToUniform(0 until SEED_COUNT)

        assertEquals(first.shotCountListA, second.shotCountListA)
        assertEquals(first.shotCountListB, second.shotCountListB)
    }

    @Test
    fun `each seed pairs the fleets of A and B with the same shooter seed`() {
        val seedRange = 5 until 5 + SEED_COUNT
        val result: ComparisonResult = compareEdgeToUniform(seedRange)

        assertEquals("edge hugging", result.nameA)
        assertEquals("uniform", result.nameB)
        assertEquals(seedRange, result.seedRange)
        for ((index, seed) in seedRange.withIndex()) {
            val fleetA: List<ShipPlacement> = BorderBiasedPlacementSource.edgeHugging.fleetList(config, seed)
            val fleetB: List<ShipPlacement> = PlannerPlacementSource.fleetList(config, seed)

            assertEquals(ShotCounter.densityShotCount(config, fleetA, seed), result.shotCountListA[index], "A $seed")
            assertEquals(ShotCounter.densityShotCount(config, fleetB, seed), result.shotCountListB[index], "B $seed")
        }
    }

    @Test
    fun `calibration, a clearly different placement is significant, edge hugging hides better than uniform`() {
        val result: ComparisonResult = compareEdgeToUniform(0 until CALIBRATION_SEED_COUNT)

        assertTrue(result.statistics.isAHidingBetter(), "z ${result.statistics.z}, mean ${result.statistics.mean}")
        assertEquals(Verdict.A_HIDES_BETTER, result.statistics.verdict())
    }

    @Test
    fun `calibration, uniform against uniform on other random streams is not significant`() {
        val shifted = ShiftedSeedPlacementSource(PlannerPlacementSource, NULL_SEED_OFFSET)
        val seedRange = 0 until CALIBRATION_SEED_COUNT
        val result: ComparisonResult = comparison.compare(
            "uniform",
            PlannerPlacementSource,
            "shifted",
            shifted,
            seedRange,
        )

        assertTrue(abs(result.statistics.z) < NULL_Z_BOUND, "z ${result.statistics.z}")
        assertEquals(Verdict.NO_SIGNIFICANT_DIFFERENCE, result.statistics.verdict())
    }

    @Test
    fun `a comparison counts the shots with the metric it was given`() {
        val parityComparison = PlacementComparison(config, ShotMetric(ShotCounter::parityShotCount))
        val seedRange = 0 until SEED_COUNT
        val countList: List<Int> = parityComparison.shotCountList(PlannerPlacementSource, seedRange)

        for ((index, seed) in seedRange.withIndex()) {
            val fleet: List<ShipPlacement> = PlannerPlacementSource.fleetList(config, seed)

            assertEquals(ShotCounter.parityShotCount(config, fleet, seed), countList[index], "seed $seed")
        }
    }

    private fun compareEdgeToUniform(seedRange: IntRange): ComparisonResult = comparison.compare(
        "edge hugging",
        BorderBiasedPlacementSource.edgeHugging,
        "uniform",
        PlannerPlacementSource,
        seedRange,
    )

    private companion object {
        const val SEED_COUNT = 10
        const val CALIBRATION_SEED_COUNT = 60
        const val NULL_SEED_OFFSET = 100_000

        /** Wider than the 2 of the verdict: a fixed seed range must not fail the test on a 5 % fluke. */
        const val NULL_Z_BOUND = 3.0
    }
}
