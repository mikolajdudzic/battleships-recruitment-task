package jd.mg.ships.engine

/**
 * The outcome of one guarded [Player] call (ADR 0004). Only the bot guard decides which case applies;
 * [Game] checks every [Answered] value against the rules (spec 6).
 */
internal sealed interface Answer<out T : Any> {
    /** The call returned [value] within `moveTimeLimit`. The value is not yet checked against the rules. */
    data class Answered<T : Any>(val value: T) : Answer<T>

    /** The call threw or returned `null`: an invalid move for `placeShip` and `chooseShot` (spec 6). */
    data object Failed : Answer<Nothing>

    /** The call took longer than `moveTimeLimit` or never returned: a loss at once (spec 6). */
    data object TimedOut : Answer<Nothing>
}
