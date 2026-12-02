package jd.mg.ships.log

import jd.mg.ships.engine.EndReason
import jd.mg.ships.engine.GameEvent
import jd.mg.ships.engine.GameListener
import jd.mg.ships.engine.GameResult
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.tournament.api.ShipPlacement
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** A zone that is not UTC, so a test proves that the zone of the clock is the one used (+02:00, no DST). */
internal val PLUS_TWO: ZoneId = ZoneOffset.ofHours(2)

/** The first instant of the sample log: 19:59:48.680 in [PLUS_TWO]. */
internal val SAMPLE_START: Instant = Instant.parse("2026-11-19T17:59:48.680Z")

/** A clock that shows whatever the test sets; reading it never changes it. */
internal class SettableClock(var now: Instant, private val zone: ZoneId) : Clock() {
    override fun instant(): Instant = now

    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = SettableClock(now, zone)
}

/** A clock that advances by [stepMillis] on every `instant()` call, whatever the number of calls per event. */
internal class SteppingClock(start: Instant, private val stepMillis: Long, private val zone: ZoneId) : Clock() {
    private var next: Instant = start

    override fun instant(): Instant {
        val current: Instant = next

        next = next.plusMillis(stepMillis)
        return current
    }

    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = SteppingClock(next, stepMillis, zone)
}

/** Sets [clock] to `start + stepMillis * k` before event number `k` (from 0) reaches [delegate]. */
internal class TickingListener(
    private val clock: SettableClock,
    private val start: Instant,
    private val stepMillis: Long,
    private val delegate: GameListener,
) : GameListener {
    private var eventCount = 0

    override fun onEvent(event: GameEvent) {
        clock.now = start.plusMillis(stepMillis * eventCount)
        eventCount++
        delegate.onEvent(event)
    }
}

internal fun resultOf(
    winner: PlayerId,
    player1ShotCount: Int = 0,
    player2ShotCount: Int = 0,
    player1Fleet: List<ShipPlacement> = emptyList(),
    player2Fleet: List<ShipPlacement> = emptyList(),
) = GameResult(winner, EndReason.FLEET_SUNK, player1ShotCount, player2ShotCount, player1Fleet, player2Fleet)

/** Reads the hand-written expected log `src/test/resources/golden/<name>`. */
internal fun goldenLog(name: String): String {
    val stream = checkNotNull(GameLogGoldenTest::class.java.getResourceAsStream("/golden/$name")) {
        "missing golden log $name"
    }

    return stream.use { String(it.readBytes(), Charsets.UTF_8) }
}
