package jd.mg.ships.bot.simulation

/** The size of the opt-in measurement, set by the Gradle task `simulation` through a system property. */
internal object SimulationSettings {
    const val SEED_COUNT_PROPERTY = "ships.simulation.seeds"
    const val DEFAULT_SEED_COUNT = 1000

    /** The seeds of the real measurement: `0 until` the property, or [DEFAULT_SEED_COUNT] when it is unset. */
    fun seedRange(): IntRange = TODO()

    /** [value] as a seed count; `null` gives [DEFAULT_SEED_COUNT]. Throws if it is not a positive integer. */
    fun seedCount(value: String?): Int = TODO()
}
