# ADR 0004: Game loop behind a trusted Player port, the bot guard as the only trust boundary, events for the log

- **Status:** Proposed (accepted on merge)
- **Date:** 2026-12-01

## Context

Step 2 of the plan adds the game loop (`jd.mg.ships.engine.Game`). Section 6 of the
[game rules](../specs/game-rules.md) requires that the engine never trusts a bot: an exception or `null`
is an invalid move, a move over `moveTimeLimit` or one that never returns loses at once, and the bot gets
fresh read-only copies of its lists. The timing model (worker thread, hard deadline) is step 3 (D6).
The log (step 4a, D7) is written once at the end, each line stamped from the injected `Clock` at the
moment of its event, and contains only valid actions. The game loop is the riskiest code and the most
likely target of a live change in the interview (invalid-move limit, retryable timeout, turn rule).

## Decision

- **Port.** `Game` talks to an internal `Player` interface that mirrors `Bot` method for method; each
  method returns `Answer<T>`: `Answered(value)`, `Failed` (the call threw or returned `null`) or
  `TimedOut` (over the limit or never returned). `onShotResult` returns `Answer<Unit>`.
- **One trust boundary.** The bot guard (step 3) is the only adapter from `Bot` to `Player` and the
  only code that catches `Throwable`, maps `null` and null fields to `Failed`, measures time and hands
  the bot read-only copies of its list arguments. `Game` has no `try`/`catch`, no clock and no time
  source; an exception thrown by a `Player` is an engine bug and propagates.
- **Rule validity stays in `Game`.** Every `Answered` value is checked by the rules core
  (`FleetPlacement`, `TargetBoard`).
- **One function requests a move** in both phases: after `Failed` or a rule-invalid answer it asks the
  same player again with equal arguments, computed fresh; `TimedOut` forfeits at once; reaching
  `RulesConfig.maxConsecutiveInvalidMoves` consecutive invalid answers forfeits. The counter is local to
  that function: a new request starts only after the player's previous move was valid, so it always
  starts at zero. `onShotResult` is not a move and never touches it.
- **First shooter.** Drawn once from the injected `Random`, in one function, after both fleets are
  complete. `Game` uses `Random` for nothing else.
- **Events.** `Game` reports perspective-neutral events to a `(GameEvent) -> Unit` listener,
  synchronously, when each fact is decided: `ShipPlaced(player, ship)` per accepted ship,
  `ShotFired(shooter, shot)` per valid shot, and `GameOver(result)` once, last. A valid shot is counted
  and `ShotFired` emitted before `onShotResult` is called. `GameOver` carries the `GameResult` that
  `play()` returns. Invalid answers and timeouts emit nothing. The log recorder (`log`, step 4a) stamps
  each event from the `Clock` on receipt and projects player 1's perspective. `log` may depend on
  `engine`; `engine` never depends on `log`.

## Rejected alternatives

- **`Game` catches exceptions and measures time itself:** the rule "an exception is an invalid move"
  would live in two places, every game-loop test would need threads or clocks, and a test fixture's
  `AssertionError` would be swallowed as an invalid move.
- **A separate result type for `onShotResult`:** the bot guard would need a second guard function or a
  mapping, for no gain.
- **Two explicit loops, one per phase:** the invalid-move and timeout rules would exist twice, and a
  live change would need two edits.
- **`play()` returns the events and the recorder stamps them afterwards:** every stamp would be the end
  of the game, against D7.
- **An observer interface with one method per event:** default methods would silently ignore a new event
  type; with a sealed `GameEvent` an exhaustive `when` in the recorder fails to compile instead.
- **`Game` stamps events from a `Clock`:** makes the loop time-dependent; only the log needs time.
- **A test-only `firstShooter` override:** a production parameter that bypasses the rule under test.

## Consequences

- Game-loop tests use scripted players: no threads, sleeps or clocks. A scripted player throws
  `AssertionError` on an unexpected call, so the test fails rather than the game counting a move.
- `Game` terminates only if every `Player` call returns; the bot guard's hard deadline guarantees it.
- Making a timeout retryable is a one-branch change in `Game`, but the bot guard must then run all calls
  of one bot on a single worker thread so a retry never overlaps an abandoned call. Under the current
  rules no call follows a timeout.
- The bot guard needs its own tests for exceptions, `null`, null fields, timing and argument mutation;
  `Game` tests do not cover them.
- A bug in the bot guard that lets an exception escape crashes the game instead of counting as an
  invalid move.
- The timing model of step 3 (D6) gets its own ADR, now 0005; PLAN step 3 is updated accordingly.
