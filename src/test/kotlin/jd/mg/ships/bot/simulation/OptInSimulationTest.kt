package jd.mg.ships.bot.simulation

import org.junit.jupiter.api.Tag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The real, opt-in measurements: thousands of games, so they are not part of `./gradlew check`. Run them with
 * `./gradlew simulation` (1000 seeds each) or `./gradlew simulation -Pseeds=2000`; the tables are printed to the
 * console. The seeds are the fixed range `0 until seeds`, the same for every comparison.
 */
@Tag("simulation")
class OptInSimulationTest {
    private val seedRange: IntRange = SimulationSettings.seedRange()
    private val comparison = PlacementComparison()

    @Test
    fun `placement sources against the uniform planner, on paired seeds`() {
        val shifted = ShiftedSeedPlacementSource(PlannerPlacementSource, NULL_SEED_OFFSET)
        val uniformList: List<Int> = comparison.shotCountList(PlannerPlacementSource, seedRange)
        val edgeList: List<Int> = comparison.shotCountList(BorderBiasedPlacementSource.edgeHugging, seedRange)
        val centreList: List<Int> = comparison.shotCountList(BorderBiasedPlacementSource.centreHugging, seedRange)
        val shiftedList: List<Int> = comparison.shotCountList(shifted, seedRange)
        val randomBotList: List<Int> = comparison.shotCountList(RandomBotPlacementSource, seedRange)
        val resultList: List<ComparisonResult> = listOf(
            ComparisonResult("edge hugging", "uniform", seedRange, edgeList, uniformList),
            ComparisonResult("centre hugging", "uniform", seedRange, centreList, uniformList),
            ComparisonResult("uniform", "uniform, other seeds", seedRange, uniformList, shiftedList),
            ComparisonResult("uniform", "random bot", seedRange, uniformList, randomBotList),
        )

        println(ComparisonReport.table(resultList))
        assertTrue(resultList.first().statistics.isAHidingBetter(), "the calibration source must differ from uniform")
    }

    @Test
    fun `soft placement weights against neutral weights, on paired seeds`() {
        val neutralList: List<Int> = comparison.shotCountList(WeightedPlacementSource.neutral, seedRange)
        val sourceMap: Map<String, PlacementSource> = linkedMapOf(
            "vertical" to WeightedPlacementSource.vertical,
            "horizontal" to WeightedPlacementSource.horizontal,
            "avoiding columns" to WeightedPlacementSource.avoidingColumns,
            "preferring columns" to WeightedPlacementSource.preferringColumns,
            "grouped" to WeightedPlacementSource.grouped,
            "spread" to WeightedPlacementSource.spread,
            "all tips" to WeightedPlacementSource.allTips,
            "planner" to PlannerPlacementSource,
        )
        val resultList: List<ComparisonResult> = sourceMap.map { (name, source) ->
            ComparisonResult(name, "neutral", seedRange, comparison.shotCountList(source, seedRange), neutralList)
        }

        println(ComparisonReport.table(resultList))
    }

    @Test
    fun `soft placement weights against neutral weights, measured with the parity hunt shooter`() {
        val parityComparison = PlacementComparison(metric = ShotMetric(ShotCounter::parityShotCount))
        val neutralList: List<Int> = parityComparison.shotCountList(WeightedPlacementSource.neutral, seedRange)
        val sourceMap: Map<String, PlacementSource> = linkedMapOf(
            "vertical" to WeightedPlacementSource.vertical,
            "horizontal" to WeightedPlacementSource.horizontal,
            "avoiding columns" to WeightedPlacementSource.avoidingColumns,
            "preferring columns" to WeightedPlacementSource.preferringColumns,
            "grouped" to WeightedPlacementSource.grouped,
            "spread" to WeightedPlacementSource.spread,
            "all tips" to WeightedPlacementSource.allTips,
            "planner" to PlannerPlacementSource,
            "edge hugging" to BorderBiasedPlacementSource.edgeHugging,
            "centre hugging" to BorderBiasedPlacementSource.centreHugging,
        )
        val resultList: List<ComparisonResult> = sourceMap.map { (name, source) ->
            val countList: List<Int> = parityComparison.shotCountList(source, seedRange)

            ComparisonResult(name, "neutral", seedRange, countList, neutralList)
        }

        println("parity hunt shooter, mean shots of the neutral placement ${"%.2f".format(neutralList.average())}")
        println(ComparisonReport.table(resultList))
    }

    @Test
    fun `tournament bot against random bot through the engine`() {
        playAndPrint(Opponent.randomBot)
    }

    @Test
    fun `tournament bot against parity hunt bot through the engine`() {
        playAndPrint(Opponent.parityHuntBot)
    }

    @Test
    fun `two tournament bots against each other through the engine`() {
        playAndPrint(Opponent.tournamentBot)
    }

    private fun playAndPrint(opponent: Opponent) {
        val summary: MatchSummary = BotMatchSimulation(opponent = opponent).run(seedRange)

        println(
            "tournament bot vs ${summary.opponentName}, ${summary.gameCount} games: won ${summary.botWinCount} " +
                "(${"%.2f".format(summary.botWinPercentage)} %), forfeits ${summary.forfeitCount}, " +
                "invalid moves ${summary.invalidMoveCount}, mean shots bot ${"%.2f".format(summary.botMeanShots)}, " +
                "${summary.opponentName} needs ${"%.2f".format(summary.opponentMeanShots)} on the same fleets",
        )
        assertEquals(0, summary.forfeitCount)
        assertEquals(0, summary.invalidMoveCount)
    }

    private companion object {
        const val NULL_SEED_OFFSET = 100_000
    }
}
