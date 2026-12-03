package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig
import java.util.Locale

/** The shots needed on every seed of [seedRange] by one shooter against the fleets of A and of B. */
internal class ComparisonResult(
    val nameA: String,
    val nameB: String,
    val seedRange: IntRange,
    val shotCountListA: List<Int>,
    val shotCountListB: List<Int>,
) {
    init {
        require(shotCountListA.size == seedRange.count() && shotCountListB.size == seedRange.count()) {
            "one count per seed is needed: ${seedRange.count()} seeds, ${shotCountListA.size} and " +
                "${shotCountListB.size} counts"
        }
    }

    /** `shots(A) - shots(B)` per seed. */
    val differenceList: List<Int> = shotCountListA.zip(shotCountListB) { a, b -> a - b }
    val meanA: Double = shotCountListA.average()
    val meanB: Double = shotCountListB.average()
    val statistics = PairedStatistics(differenceList)
}

/**
 * A readable table of results, one row each. Mind the number of rows: every row is judged at two standard errors, so
 * one "A hides better" among many rows that should show nothing is weak evidence (about 5 % of the null rows do it).
 */
internal object ComparisonReport {
    private const val ROW_FORMAT = "%6s %8s %8s %9s %7s %8s  %s"

    fun table(resultList: List<ComparisonResult>): String {
        val labelList: List<String> = resultList.map { "${it.nameA} vs ${it.nameB}" }
        val labelWidth: Int = (labelList + HEADER_LABEL).maxOf { it.length }
        val header: String = line(HEADER_LABEL, labelWidth, "n", "mean A", "mean B", "mean A-B", "SE", "z", "verdict")
        val rowList: List<String> = resultList.mapIndexed { index, result -> row(labelList[index], labelWidth, result) }

        return (listOf(header) + rowList).joinToString("\n")
    }

    private fun row(label: String, labelWidth: Int, result: ComparisonResult): String {
        val statistics: PairedStatistics = result.statistics

        return line(
            label,
            labelWidth,
            statistics.count.toString(),
            number(result.meanA),
            number(result.meanB),
            number(statistics.mean),
            number(statistics.standardError),
            number(statistics.z),
            verdictText(statistics.verdict()),
        )
    }

    private fun line(label: String, labelWidth: Int, vararg columnArray: String): String =
        label.padEnd(labelWidth) + " " + String.format(Locale.ROOT, ROW_FORMAT, *columnArray)

    private fun number(value: Double): String = String.format(Locale.ROOT, "%.2f", value)

    private fun verdictText(verdict: Verdict): String = when (verdict) {
        Verdict.A_HIDES_BETTER -> "A hides better than B"
        Verdict.B_HIDES_BETTER -> "B hides better than A"
        Verdict.NO_SIGNIFICANT_DIFFERENCE -> "no significant difference"
    }

    private const val HEADER_LABEL = "A vs B"
}

/**
 * The measurement of ADR 0006: does placement source A hide ships better than source B? On every seed of a fixed
 * range, a shooter (by default our density shooter, the same shooter seed for both) sinks the fleet of A and the fleet
 * of B, and the number of shots is compared in pairs. More shots means the fleet hides better; A hides better than
 * B when the mean of `shots(A) - shots(B)` is more than two standard errors above 0
 * ([PairedStatistics.isAHidingBetter]). Fix the seed range before measuring; use at least 1000 seeds for a real
 * measurement.
 *
 * Run the real, opt-in measurement with `./gradlew simulation` (1000 paired seeds) or
 * `./gradlew simulation -Pseeds=2000`; the tables are printed to the console (`OptInSimulationTest`). To measure a
 * new source, add a comparison there. `./gradlew check` runs only small checks of the harness.
 */
internal class PlacementComparison(
    private val config: RulesConfig = RulesConfig.DEFAULT,
    private val metric: ShotMetric = ShotMetric(ShotCounter::densityShotCount),
) {
    fun compare(
        nameA: String,
        sourceA: PlacementSource,
        nameB: String,
        sourceB: PlacementSource,
        seedRange: IntRange,
    ): ComparisonResult = ComparisonResult(
        nameA,
        nameB,
        seedRange,
        shotCountList(sourceA, seedRange),
        shotCountList(sourceB, seedRange),
    )

    fun shotCountList(source: PlacementSource, seedRange: IntRange): List<Int> =
        seedRange.map { metric.shotCount(config, source.fleetList(config, it), it) }
}
