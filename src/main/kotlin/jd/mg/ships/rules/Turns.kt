package jd.mg.ships.rules

import jd.mg.ships.tournament.api.ShotResult

/** Turn order (spec 4, rule 4). */
internal class Turns {
    /** True if a valid shot with [result] lets the same player shoot again. Today no result does. */
    fun grantsExtraShot(result: ShotResult): Boolean = when (result) {
        ShotResult.MISS, ShotResult.HIT, ShotResult.SUNK -> false
    }

    /** The player who shoots after [shooter] made a valid shot with [result]. */
    fun nextShooter(shooter: PlayerId, result: ShotResult): PlayerId =
        if (grantsExtraShot(result)) shooter else shooter.opponent
}
