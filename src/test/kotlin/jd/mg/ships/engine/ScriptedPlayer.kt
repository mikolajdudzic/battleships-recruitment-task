package jd.mg.ships.engine

import jd.mg.ships.engine.Answer.Answered
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import kotlin.random.Random

/** One entry of the shared call log: a call to a player, a use of the random source or an emitted event. */
internal sealed interface Call {
    data class PlaceShip(val player: PlayerId, val ownFleet: List<ShipPlacement>, val remainingShipSizes: List<Int>) :
        Call

    data class ChooseShot(val player: PlayerId, val availablePositions: List<Position>) : Call

    data class OnShotResult(val player: PlayerId, val shot: Shot) : Call

    data object RandomDraw : Call

    data class Emitted(val event: GameEvent) : Call
}

/** A player that answers from queues and records every call; an empty queue is a loud test failure. */
internal class ScriptedPlayer(
    private val id: PlayerId,
    private val callLog: MutableList<Call>,
    placements: List<Answer<ShipPlacement>>,
    shots: List<Answer<Position>>,
    results: List<Answer<Unit>>,
) : Player {
    private val placementQueue = ArrayDeque(placements)
    private val shotQueue = ArrayDeque(shots)
    private val resultQueue = ArrayDeque(results)

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): Answer<ShipPlacement> {
        callLog += Call.PlaceShip(id, ownFleet.toList(), remainingShipSizes.toList())
        return placementQueue.removeFirstOrNull() ?: throw AssertionError("unexpected call placeShip of $id")
    }

    override fun chooseShot(availablePositions: List<Position>): Answer<Position> {
        callLog += Call.ChooseShot(id, availablePositions.toList())
        return shotQueue.removeFirstOrNull() ?: throw AssertionError("unexpected call chooseShot of $id")
    }

    override fun onShotResult(shot: Shot): Answer<Unit> {
        callLog += Call.OnShotResult(id, shot)
        return resultQueue.removeFirstOrNull() ?: Answered(Unit)
    }
}

internal enum class Draw { ZEROS, ONES }

/** A random source whose bits are all zero or all one; every use is recorded as [Call.RandomDraw]. */
internal class FixedBitsRandom(private val draw: Draw, private val callLog: MutableList<Call>) : Random() {
    override fun nextBits(bitCount: Int): Int {
        callLog += Call.RandomDraw
        return if (draw == Draw.ZEROS || bitCount == 0) 0 else -1 ushr (Int.SIZE_BITS - bitCount)
    }
}

/** The answers of one player, in the order in which its calls come. */
internal data class Script(
    val placements: List<Answer<ShipPlacement>>,
    val shots: List<Answer<Position>>,
    val results: List<Answer<Unit>> = emptyList(),
)

internal fun pos(x: Int, y: Int) = Position(x, y)

internal fun ship(size: Int, x: Int, y: Int, direction: Direction = HORIZONTAL) =
    ShipPlacement(size, Position(x, y), direction)

internal fun answeredShipList(shipList: List<ShipPlacement>): List<Answer<ShipPlacement>> = shipList.map(::Answered)

internal fun answeredPositionList(positionList: List<Position>): List<Answer<Position>> = positionList.map(::Answered)

/** 4 x 2 board, two ships of size 2: small, non-square, and a corner touch is possible. */
internal val SMALL_CONFIG = RulesConfig(boardWidth = 4, boardHeight = 2, fleet = listOf(2, 2))

/** Player 1's fleet; the two ships touch at the corner (1,0)-(2,1), which is valid (spec 3.2). */
internal val FLEET_1 = listOf(ship(2, 0, 0, HORIZONTAL), ship(2, 2, 1, HORIZONTAL))

/** Player 2's fleet, different from player 1's. */
internal val FLEET_2 = listOf(ship(2, 0, 0, VERTICAL), ship(2, 2, 0, VERTICAL))

/** Every cell of the 4 x 2 board, row by row (`y` outer, `x` inner). */
internal val SMALL_BOARD = listOf(
    pos(0, 0),
    pos(1, 0),
    pos(2, 0),
    pos(3, 0),
    pos(0, 1),
    pos(1, 1),
    pos(2, 1),
    pos(3, 1),
)

/** Player 1's shots at [FLEET_2]: MISS, HIT, SUNK, HIT, SUNK (the fifth shot wins). */
internal val P1_WINNING_SHOTS = listOf(pos(1, 0), pos(0, 0), pos(0, 1), pos(2, 0), pos(2, 1))

/** Player 2's shots at [FLEET_1]: MISS, HIT, SUNK, HIT, SUNK (the fifth shot wins). */
internal val P2_WINNING_SHOTS = listOf(pos(0, 1), pos(0, 0), pos(1, 0), pos(2, 1), pos(3, 1))

internal val P1_EXPECTED_SHOTS = listOf(
    Shot(pos(1, 0), ShotResult.MISS),
    Shot(pos(0, 0), ShotResult.HIT),
    Shot(pos(0, 1), ShotResult.SUNK, FLEET_2[0]),
    Shot(pos(2, 0), ShotResult.HIT),
    Shot(pos(2, 1), ShotResult.SUNK, FLEET_2[1]),
)

internal val P2_EXPECTED_SHOTS = listOf(
    Shot(pos(0, 1), ShotResult.MISS),
    Shot(pos(0, 0), ShotResult.HIT),
    Shot(pos(1, 0), ShotResult.SUNK, FLEET_1[0]),
    Shot(pos(2, 1), ShotResult.HIT),
    Shot(pos(3, 1), ShotResult.SUNK, FLEET_1[1]),
)

/** Off the 4 x 2 board in both directions. */
internal val OFF_BOARD_SHOT = pos(9, 9)

/** Size 2 horizontal at (3,0) reaches x = 4, off the 4 x 2 board. */
internal val OFF_BOARD_SHIP = ship(2, 3, 0, HORIZONTAL)

internal fun p1Script(
    placements: List<Answer<ShipPlacement>> = answeredShipList(FLEET_1),
    shots: List<Answer<Position>> = answeredPositionList(P1_WINNING_SHOTS),
    results: List<Answer<Unit>> = emptyList(),
) = Script(placements, shots, results)

internal fun p2Script(
    placements: List<Answer<ShipPlacement>> = answeredShipList(FLEET_2),
    shots: List<Answer<Position>> = answeredPositionList(P2_WINNING_SHOTS),
    results: List<Answer<Unit>> = emptyList(),
) = Script(placements, shots, results)

internal fun winningShotListOf(player: PlayerId): List<Position> =
    if (player == PLAYER_1) P1_WINNING_SHOTS else P2_WINNING_SHOTS

internal fun scriptOf(
    player: PlayerId,
    shots: List<Answer<Position>> = answeredPositionList(winningShotListOf(player)),
    results: List<Answer<Unit>> = emptyList(),
) = if (player == PLAYER_1) p1Script(shots = shots, results = results) else p2Script(shots = shots, results = results)

/** The player that shoots first under [draw], read from a complete default game. */
internal fun firstShooterOf(draw: Draw): PlayerId = TestGame(draw = draw).also { it.play() }.firstShooter()

/**
 * A game in which only the second shooter misbehaves: the first shooter plays its winning shots, the second
 * one answers [shots] and [results]. Who shoots first follows from [draw].
 */
internal fun secondShooterTestGame(
    draw: Draw,
    shots: List<Answer<Position>>,
    results: List<Answer<Unit>> = emptyList(),
): TestGame {
    val first = firstShooterOf(draw)
    val scripts = mapOf(first to scriptOf(first), first.opponent to scriptOf(first.opponent, shots, results))
    return TestGame(
        draw = draw,
        player1Script = scripts.getValue(PLAYER_1),
        player2Script = scripts.getValue(PLAYER_2),
    )
}

/**
 * A game of two scripted players. By default it is a complete game on [SMALL_CONFIG]: both fleets are
 * placed and the first shooter sinks the opponent's fleet with the fifth shot.
 */
internal class TestGame(
    val config: RulesConfig = SMALL_CONFIG,
    draw: Draw = Draw.ZEROS,
    player1Script: Script = p1Script(),
    player2Script: Script = p2Script(),
) {
    val callLog = mutableListOf<Call>()
    val events = mutableListOf<GameEvent>()

    private val player1 = scriptedPlayer(PLAYER_1, player1Script)
    private val player2 = scriptedPlayer(PLAYER_2, player2Script)
    private val random = FixedBitsRandom(draw, callLog)

    fun play(): GameResult = Game(config, player1, player2, random, ::record).play()

    /** The player of the first `chooseShot` call. */
    fun firstShooter(): PlayerId = callLog.filterIsInstance<Call.ChooseShot>().first().player

    fun callListOf(player: PlayerId): List<Call> = callLog.filter { callPlayer(it) == player }

    private fun record(event: GameEvent) {
        events += event
        callLog += Call.Emitted(event)
    }

    private fun scriptedPlayer(id: PlayerId, script: Script) =
        ScriptedPlayer(id, callLog, script.placements, script.shots, script.results)

    private fun callPlayer(call: Call): PlayerId? = when (call) {
        is Call.PlaceShip -> call.player
        is Call.ChooseShot -> call.player
        is Call.OnShotResult -> call.player
        else -> null
    }
}

internal fun GameResult.shotCountOf(player: PlayerId): Int =
    if (player == PLAYER_1) player1ShotCount else player2ShotCount
