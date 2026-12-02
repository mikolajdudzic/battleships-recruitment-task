package jd.mg.ships.bot.simulation

/** Who hides better, by the rule of ADR 0006: the mean difference must exceed two standard errors. */
internal enum class Verdict { A_HIDES_BETTER, B_HIDES_BETTER, NO_SIGNIFICANT_DIFFERENCE }

/**
 * The statistics of paired differences `d = shots(A) - shots(B)`, one per seed. Needs at least two differences,
 * because the sample standard deviation divides by `n - 1`.
 */
internal class PairedStatistics(differenceList: List<Int>) {
    /** The number of paired seeds. */
    val count: Int = TODO()

    /** The mean difference; positive means that A needs more shots, so A hides better. */
    val mean: Double = TODO()

    /** The sample standard deviation (divides by `n - 1`). */
    val standardDeviation: Double = TODO()

    /** `standardDeviation / sqrt(n)`. */
    val standardError: Double = TODO()

    /** `mean / standardError`, kept finite: 0 when the mean is 0, and `±Z_LIMIT` when only the error is 0. */
    val z: Double = TODO()

    /** True when A hides better than B: the mean difference is positive and above two standard errors. */
    fun isAHidingBetter(): Boolean = TODO()

    /** True when B hides better than A: the mean difference is negative and below minus two standard errors. */
    fun isBHidingBetter(): Boolean = TODO()

    fun verdict(): Verdict = TODO()

    companion object {
        /** The mean must lie more than this many standard errors from 0 (ADR 0006). */
        const val SIGNIFICANCE_Z = 2.0

        /** The largest `|z|` reported; a stand-in for "infinitely many" when every difference is the same. */
        const val Z_LIMIT = 1_000_000.0
    }
}
