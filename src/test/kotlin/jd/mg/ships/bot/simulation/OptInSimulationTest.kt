package jd.mg.ships.bot.simulation

import org.junit.jupiter.api.Tag
import kotlin.test.Test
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
        val resultList: List<ComparisonResult> = listOf(
            comparison.compare(
                "edge hugging",
                BorderBiasedPlacementSource.edgeHugging,
                "uniform",
                PlannerPlacementSource,
                seedRange,
            ),
            comparison.compare(
                "centre hugging",
                BorderBiasedPlacementSource.centreHugging,
                "uniform",
                PlannerPlacementSource,
                seedRange,
            ),
            comparison.compare("uniform", PlannerPlacementSource, "uniform, other seeds", shifted, seedRange),
            comparison.compare("uniform", PlannerPlacementSource, "random bot", RandomBotPlacementSource, seedRange),
        )

        println(ComparisonReport.table(resultList))
        assertTrue(resultList.first().statistics.isBetter(), "the calibration source must differ from uniform")
    }

    @Test
    fun `tournament bot against random bot through the engine`() {
        val summary: MatchSummary = BotMatchSimulation().run(seedRange)

        println(
            "tournament bot vs random bot, ${summary.gameCount} games: won ${summary.botWinCount} " +
                "(${"%.2f".format(summary.botWinPercentage)} %), forfeits ${summary.forfeitCount}, " +
                "invalid moves ${summary.invalidMoveCount}, mean shots bot ${"%.2f".format(summary.botMeanShots)}, " +
                "random bot needs ${"%.2f".format(summary.randomMeanShots)} on the same fleets",
        )
        assertTrue(summary.forfeitCount == 0 && summary.invalidMoveCount == 0)
    }

    private companion object {
        const val NULL_SEED_OFFSET = 100_000
    }
}
