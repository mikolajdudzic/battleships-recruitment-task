package jd.mg.ships.bot.simulation

import kotlin.math.pow
import kotlin.math.sqrt

/** Who hides better, by the rule of ADR 0006: the mean difference must exceed two standard errors. */
internal enum class Verdict { A_HIDES_BETTER, B_HIDES_BETTER, NO_SIGNIFICANT_DIFFERENCE }

/**
 * The statistics of paired differences `d = shots(A) - shots(B)`, one per seed. Needs at least two differences,
 * because the sample standard deviation divides by `n - 1`.
 */
internal class PairedStatistics(differenceList: List<Int>) {
    init {
        require(differenceList.size >= 2) { "at least 2 differences are needed, got ${differenceList.size}" }
    }

    /** The number of paired seeds. */
    val count: Int = differenceList.size

    /** The mean difference; positive means that A needs more shots, so A hides better. */
    val mean: Double = differenceList.average()

    /** The sample standard deviation (divides by `n - 1`). */
    val standardDeviation: Double = sqrt(differenceList.sumOf { (it - mean).pow(2) } / (count - 1))

    /** `standardDeviation / sqrt(n)`. */
    val standardError: Double = standardDeviation / sqrt(count.toDouble())

    /** `mean / standardError`, kept finite: 0 when the mean is 0, and `±Z_LIMIT` when only the error is 0. */
    val z: Double = when {
        standardError > 0.0 -> (mean / standardError).coerceIn(-Z_LIMIT, Z_LIMIT)
        mean > 0.0 -> Z_LIMIT
        mean < 0.0 -> -Z_LIMIT
        else -> 0.0
    }

    /** True when A hides better than B: the mean difference is positive and above two standard errors. */
    fun isAHidingBetter(): Boolean = mean > SIGNIFICANCE_Z * standardError

    /** True when B hides better than A: the mean difference is negative and below minus two standard errors. */
    fun isBHidingBetter(): Boolean = mean < -SIGNIFICANCE_Z * standardError

    fun verdict(): Verdict = when {
        isAHidingBetter() -> Verdict.A_HIDES_BETTER
        isBHidingBetter() -> Verdict.B_HIDES_BETTER
        else -> Verdict.NO_SIGNIFICANT_DIFFERENCE
    }

    companion object {
        /** The mean must lie more than this many standard errors from 0 (ADR 0006). */
        const val SIGNIFICANCE_Z = 2.0

        /** The largest `|z|` reported; a stand-in for "infinitely many" when every difference is the same. */
        const val Z_LIMIT = 1_000_000.0
    }
}
