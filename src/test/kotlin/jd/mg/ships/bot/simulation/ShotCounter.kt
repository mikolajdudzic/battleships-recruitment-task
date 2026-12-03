package jd.mg.ships.bot.simulation

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.bot.BotBoard
import jd.mg.ships.bot.ShotChooser
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.rules.TargetBoard
import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random

/** A way to count the shots a shooter needs to sink [fleet]: [ShotCounter.densityShotCount] and its siblings. */
internal fun interface ShotMetric {
    fun shotCount(config: RulesConfig, fleet: List<ShipPlacement>, seed: Int): Int
}

/**
 * How many shots a shooter needs to sink a whole fleet that it cannot see: the metric of ADR 0006. The shooter
 * gets only the unshot positions and the results of its own shots, like in a game.
 */
internal object ShotCounter {
    /** The shooter has a random stream of its own: its seed is the placement seed xor this mask. */
    const val SHOOTER_STREAM_MASK = 0x5A5A5A5A

    /** The shots our density shooter (`ShotChooser`) needs, with a shooter random stream made from [seed]. */
    fun densityShotCount(config: RulesConfig, fleet: List<ShipPlacement>, seed: Int): Int {
        val board = BotBoard(config.boardWidth, config.boardHeight)
        val chooser = ShotChooser(board, config.fleet, shooterStream(seed))

        return shotCount(config, fleet, DensityShooter(chooser))
    }

    /** The shots a `RandomBot` needs, which ignores the results. */
    fun randomShotCount(config: RulesConfig, fleet: List<ShipPlacement>, seed: Int): Int =
        shotCount(config, fleet, BotShooter(RandomBot(config, shooterStream(seed))))

    /** The shots a [ParityHuntBot] needs: checkerboard hunt, then it finishes the ship along its axis. */
    fun parityShotCount(config: RulesConfig, fleet: List<ShipPlacement>, seed: Int): Int =
        shotCount(config, fleet, BotShooter(ParityHuntBot(config, shooterStream(seed))))

    private fun shooterStream(seed: Int): Random = Random(seed xor SHOOTER_STREAM_MASK)

    private fun shotCount(config: RulesConfig, fleet: List<ShipPlacement>, shooter: Shooter): Int {
        val target = TargetBoard(config, fleet)
        var count = 0

        while (!target.isFleetSunk) {
            val shot: Shot = target.shoot(shooter.choose(target.unshotPositionList()))

            shooter.record(shot)
            count++
        }
        return count
    }
}

private interface Shooter {
    fun choose(availableList: List<Position>): Position

    fun record(shot: Shot)
}

private class DensityShooter(private val chooser: ShotChooser) : Shooter {
    override fun choose(availableList: List<Position>): Position = chooser.choose(availableList)

    override fun record(shot: Shot) = chooser.record(shot)
}

private class BotShooter(private val bot: Bot) : Shooter {
    override fun choose(availableList: List<Position>): Position = bot.chooseShot(availableList)

    override fun record(shot: Shot) = bot.onShotResult(shot)
}
