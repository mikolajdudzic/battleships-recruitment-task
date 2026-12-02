package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig

/** The shots needed on every seed of [seedRange] by the density shooter against the fleets of A and of B. */
internal class ComparisonResult(
    val nameA: String,
    val nameB: String,
    val seedRange: IntRange,
    val shotCountListA: List<Int>,
    val shotCountListB: List<Int>,
) {
    /** `shots(A) - shots(B)` per seed. */
    val differenceList: List<Int> = TODO()
    val meanA: Double = TODO()
    val meanB: Double = TODO()
    val statistics: PairedStatistics = TODO()
}

/** A readable table of results, one row each. */
internal object ComparisonReport {
    fun table(resultList: List<ComparisonResult>): String = TODO()
}

/**
 * The measurement of ADR 0006: does placement source A hide ships better than source B? On every seed of a fixed
 * range, our density shooter (the same shooter seed for both) sinks the fleet of A and the fleet of B, and the
 * number of shots is compared in pairs. More shots means the fleet hides better.
 *
 * Run the real, opt-in measurement with `./gradlew simulation` (1000 paired seeds) or
 * `./gradlew simulation -Pseeds=2000`; it prints a table. `./gradlew check` runs only small checks of the harness.
 */
internal class PlacementComparison(private val config: RulesConfig = RulesConfig.DEFAULT) {
    /** The shots our density shooter needs on the fleet of [source] for every seed of [seedRange]. */
    fun shotCountList(source: PlacementSource, seedRange: IntRange): List<Int> = TODO()

    fun compare(
        nameA: String,
        sourceA: PlacementSource,
        nameB: String,
        sourceB: PlacementSource,
        seedRange: IntRange,
    ): ComparisonResult = TODO()
}
