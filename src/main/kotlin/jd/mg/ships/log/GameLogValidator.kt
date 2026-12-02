package jd.mg.ships.log

import jd.mg.ships.rules.RulesConfig

/** Checks a finished game log against the rules of [config] (spec 8.1). Replays the shots with the rules core. */
@Suppress("UnusedPrivateProperty") // skeleton, TDD step 4b; removed with the logic
internal class GameLogValidator(private val config: RulesConfig) {
    /**
     * Returns the problems found, in file order; an empty list means the log is valid.
     * A syntax error is the only problem returned for its text.
     */
    @Suppress("UNUSED_PARAMETER") // skeleton, TDD step 4b
    fun validate(text: String): List<LogProblem> = TODO("step 4b")
}
