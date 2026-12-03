package jd.mg.ships.log

import jd.mg.ships.engine.Call
import jd.mg.ships.engine.Done
import jd.mg.ships.engine.Failed
import jd.mg.ships.engine.Game
import jd.mg.ships.engine.ReportAnswer
import jd.mg.ships.engine.ScriptedPlayer
import jd.mg.ships.engine.ShipAnswer
import jd.mg.ships.engine.ShipChosen
import jd.mg.ships.engine.ShotAnswer
import jd.mg.ships.engine.ShotChosen
import jd.mg.ships.engine.TimedOut
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Whole games through the real [Game], with the recorder as listener. The expected logs are written by hand
 * from spec 8 and 11 and live in `src/test/resources/golden/`; they are never produced by running the code.
 * The clock moves by 10 ms for every event, so line `k` is stamped 19:59:48.680 + 10 ms * k.
 */
class GameLogGoldenTest {
    /** 5 x 3 board, fleet [2] (spec 11). */
    private val tiny = RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(2))

    /** 5 x 3 board, two ships of size 2, for the forfeits during placement. */
    private val twoShips = RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(2, 2))

    private fun ship(x: Int, y: Int, size: Int = 2, vertical: Boolean = false) =
        ShipPlacement(size, Position(x, y), if (vertical) VERTICAL else HORIZONTAL)

    private fun placementList(vararg answer: ShipAnswer): List<ShipAnswer> = answer.toList()

    private fun shotList(vararg answer: ShotAnswer): List<ShotAnswer> = answer.toList()

    private fun shot(x: Int, y: Int) = ShotChosen(Position(x, y))

    /** A seed whose draw gives [first]; the draw is the one the spec describes: one pick of the two players. */
    private fun seedDrawing(first: PlayerId): Int = generateSequence(0) { it + 1 }
        .first { PlayerId.entries.random(Random(it)) == first }

    private fun playedLog(
        config: RulesConfig,
        first: PlayerId,
        player1: Triple<List<ShipAnswer>, List<ShotAnswer>, List<ReportAnswer>>,
        player2: Triple<List<ShipAnswer>, List<ShotAnswer>, List<ReportAnswer>>,
    ): String {
        val clock = SettableClock(SAMPLE_START, PLUS_TWO)
        val recorder = GameLogRecorder(clock)
        val listener = TickingListener(clock, SAMPLE_START, 10, recorder)
        val callLog = mutableListOf<Call>()
        val player1Player = ScriptedPlayer(PLAYER_1, callLog, player1.first, player1.second, player1.third)
        val player2Player = ScriptedPlayer(PLAYER_2, callLog, player2.first, player2.second, player2.third)

        Game(config, player1Player, player2Player, Random(seedDrawing(first)), listener).play()
        return recorder.text()
    }

    private fun script(
        placements: List<ShipAnswer>,
        shots: List<ShotAnswer> = emptyList(),
        results: List<ReportAnswer> = emptyList(),
    ) = Triple(placements, shots, results)

    // forfeit during placement

    @Test
    fun `forfeit during placement of player 1 lists the accepted ship and has no enemy-ship and no shots`() {
        val player1 = script(placementList(ShipChosen(ship(0, 0)), Failed, ShipChosen(ship(4, 0)), Failed))

        val log = playedLog(twoShips, PLAYER_1, player1, script(placementList()))

        assertEquals(goldenLog("forfeit-placement-player1.log"), log)
    }

    @Test
    fun `forfeit during placement of player 2 lists both ships of player 1 and the one accepted ship of player 2`() {
        val player1 = script(placementList(ShipChosen(ship(0, 0)), ShipChosen(ship(0, 2))))
        val player2 = script(placementList(ShipChosen(ship(3, 0)), TimedOut))

        val log = playedLog(twoShips, PLAYER_1, player1, player2)

        assertEquals(goldenLog("forfeit-placement-player2.log"), log)
    }

    @Test
    fun `forfeit during placement does not depend on who would have shot first`() {
        val player1 = script(placementList(ShipChosen(ship(0, 0)), ShipChosen(ship(0, 2))))
        val player2 = script(placementList(ShipChosen(ship(3, 0)), TimedOut))

        val log = playedLog(twoShips, PLAYER_2, player1, player2)

        assertEquals(goldenLog("forfeit-placement-player2.log"), log)
    }

    // forfeit during shooting

    @Test
    fun `forfeit by timeout during shooting logs only the valid shots`() {
        val player1 = script(placementList(ShipChosen(ship(0, 0))), shotList(shot(0, 0), shot(3, 2)))
        val player2 = script(placementList(ShipChosen(ship(3, 2))), shotList(shot(1, 0), TimedOut))

        val log = playedLog(tiny, PLAYER_1, player1, player2)

        assertEquals(goldenLog("forfeit-shooting-timeout.log"), log)
    }

    @Test
    fun `forfeit by three invalid moves during shooting logs and counts only the valid shots`() {
        val player1 = script(
            placementList(ShipChosen(ship(0, 0))),
            shotList(shot(0, 0), shot(0, 0), shot(7, 7), Failed),
        )
        val player2 = script(placementList(ShipChosen(ship(3, 2))), shotList(shot(1, 0)))

        val log = playedLog(tiny, PLAYER_1, player1, player2)

        assertEquals(goldenLog("forfeit-shooting-invalid-moves.log"), log)
    }

    @Test
    fun `invalid moves that do not reach the limit leave no line`() {
        val player1 = script(
            placementList(ShipChosen(ship(0, 0))),
            shotList(shot(0, 0), shot(9, 9), shot(0, 0), shot(3, 2)),
        )
        val player2 = script(placementList(ShipChosen(ship(3, 2))), shotList(shot(1, 0), TimedOut))

        val log = playedLog(tiny, PLAYER_1, player1, player2)

        assertEquals(goldenLog("forfeit-shooting-timeout.log"), log)
    }

    // a complete game on a 5 x 3 board with fleet [2]

    @Test
    fun `small game won by player 1 who shoots first`() {
        val player1 = script(placementList(ShipChosen(ship(0, 0))), shotList(shot(0, 0), shot(3, 2), shot(4, 2)))
        val player2 = script(placementList(ShipChosen(ship(3, 2))), shotList(shot(1, 0), shot(4, 2)))

        val log = playedLog(tiny, PLAYER_1, player1, player2)

        assertEquals(goldenLog("small-game-player1-wins.log"), log)
    }

    @Test
    fun `small game won by player 2 who shoots first, the first shot line is an enemy-shot`() {
        val player1 = script(placementList(ShipChosen(ship(2, 1, vertical = true))), shotList(shot(0, 0)))
        val player2 = script(
            placementList(ShipChosen(ship(4, 0, vertical = true))),
            shotList(shot(2, 1), shot(2, 2)),
        )

        val log = playedLog(tiny, PLAYER_2, player1, player2)

        assertEquals(goldenLog("small-game-player2-wins.log"), log)
    }

    // onShotResult timeout after a valid shot that does not win

    @Test
    fun `timeout in onShotResult of player 1 keeps its shot in the log and counts it, then player 1 loses`() {
        val player1 = script(
            placementList(ShipChosen(ship(0, 0))),
            shotList(shot(3, 2)),
            listOf(TimedOut),
        )
        val player2 = script(placementList(ShipChosen(ship(3, 2))))

        val log = playedLog(tiny, PLAYER_1, player1, player2)

        assertEquals(goldenLog("shot-result-timeout-player1.log"), log)
    }

    @Test
    fun `timeout in onShotResult of player 2 keeps its enemy-shot in the log and counts it, then player 1 wins`() {
        val player1 = script(placementList(ShipChosen(ship(0, 0))))
        val player2 = script(
            placementList(ShipChosen(ship(3, 2))),
            shotList(shot(0, 0)),
            listOf(TimedOut),
        )

        val log = playedLog(tiny, PLAYER_2, player1, player2)

        assertEquals(goldenLog("shot-result-timeout-player2.log"), log)
    }

    @Test
    fun `Done from onShotResult changes nothing in the log of the small game`() {
        val player1 = script(
            placementList(ShipChosen(ship(0, 0))),
            shotList(shot(0, 0), shot(3, 2), shot(4, 2)),
            listOf(Done, Done, Done),
        )
        val player2 = script(placementList(ShipChosen(ship(3, 2))), shotList(shot(1, 0), shot(4, 2)))

        val log = playedLog(tiny, PLAYER_1, player1, player2)

        assertEquals(goldenLog("small-game-player1-wins.log"), log)
    }

    @Test
    fun `a timeout in onShotResult of the winning shot still ends the log with a win`() {
        val player1 = script(
            placementList(ShipChosen(ship(0, 0))),
            shotList(shot(0, 0), shot(3, 2), shot(4, 2)),
            listOf(Done, Done, TimedOut),
        )
        val player2 = script(placementList(ShipChosen(ship(3, 2))), shotList(shot(1, 0), shot(4, 2)))

        val log = playedLog(tiny, PLAYER_1, player1, player2)

        assertEquals(goldenLog("small-game-player1-wins.log"), log)
    }

    @Test
    fun `an exception in onShotResult of the winning shot still ends the log with a win`() {
        val player1 = script(
            placementList(ShipChosen(ship(0, 0))),
            shotList(shot(0, 0), shot(3, 2), shot(4, 2)),
            listOf(Done, Done, Failed),
        )
        val player2 = script(placementList(ShipChosen(ship(3, 2))), shotList(shot(1, 0), shot(4, 2)))

        val log = playedLog(tiny, PLAYER_1, player1, player2)

        assertEquals(goldenLog("small-game-player1-wins.log"), log)
    }
}
