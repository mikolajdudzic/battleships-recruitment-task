package jd.mg.ships.bot.simulation

/** The size of the opt-in measurement, set by the Gradle task `simulation` through a system property. */
internal object SimulationSettings {
    const val SEED_COUNT_PROPERTY = "ships.simulation.seeds"
    const val DEFAULT_SEED_COUNT = 1000

    /** A paired statistic needs two seeds. */
    const val MIN_SEED_COUNT = 2

    /** The seeds of the real measurement: `0 until` the property, or [DEFAULT_SEED_COUNT] when it is unset. */
    fun seedRange(): IntRange = 0 until seedCount(System.getProperty(SEED_COUNT_PROPERTY))

    /** [value] as a seed count; `null` gives [DEFAULT_SEED_COUNT]. Throws unless it is an integer, at least 2. */
    fun seedCount(value: String?): Int {
        if (value == null) return DEFAULT_SEED_COUNT

        val count: Int? = value.toIntOrNull()

        require(count != null && count >= MIN_SEED_COUNT) {
            "$SEED_COUNT_PROPERTY must be an integer of at least $MIN_SEED_COUNT, was '$value'"
        }
        return count
    }
}
