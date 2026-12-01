package jd.mg.ships.rules

/** Turn order (spec 4, rule 4): after every valid shot the turn passes to the other player. */
internal class Turns {
    /** The player who shoots after [shooter] made a valid shot. */
    fun nextShooter(shooter: PlayerId): PlayerId = shooter.opponent
}
