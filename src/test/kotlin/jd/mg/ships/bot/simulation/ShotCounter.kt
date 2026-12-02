package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.ShipPlacement

/**
 * How many shots a shooter needs to sink a whole fleet that it cannot see: the metric of ADR 0006. The shooter
 * gets only the unshot positions and the results of its own shots, like in a game.
 */
internal object ShotCounter {
    /** The shooter has a random stream of its own: its seed is the placement seed xor this mask. */
    const val SHOOTER_STREAM_MASK = 0x5A5A5A5A

    /** The shots our density shooter (`ShotChooser`) needs, with a shooter random stream made from [seed]. */
    fun densityShotCount(config: RulesConfig, fleet: List<ShipPlacement>, seed: Int): Int = TODO()

    /** The shots a `RandomBot` needs, which ignores the results. */
    fun randomShotCount(config: RulesConfig, fleet: List<ShipPlacement>, seed: Int): Int = TODO()
}
