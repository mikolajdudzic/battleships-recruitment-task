# ADR 0004: Game loop behind a trusted Player port, the bot guard as the only trust boundary, events for the log

- **Status:** Accepted, amended 2026-12-02 (see the note at the end)
- **Date:** 2026-12-01

## Context

This ADR covers the game loop (`jd.mg.ships.engine.Game`). Section 6 of the
[game rules](../specs/game-rules.md) requires that the engine never trusts a bot: an exception or `null`
is an invalid move, a move over `moveTimeLimit` or one that never returns loses at once, and the bot gets
fresh read-only copies of its lists. The timing model (worker thread, hard deadline) belongs to the bot guard and has its own ADR
([ADR 0005](0005-bot-guard-timing-model.md)). The log is written once at the end, each line stamped from the injected `Clock` at the
moment of its event, and contains only valid actions. The game loop is the riskiest code and the most
likely target of a live change in the interview (invalid-move limit, retryable timeout, turn rule).

## Decision

- **Port.** `Game` talks to an internal `Player` interface that mirrors `Bot` method for method
  (`Bot.placeShip` is called `chooseShip` here: the bot only proposes a ship, the game places it). Each
  method returns its own non-generic answer type: `ShipAnswer` (`ShipChosen(placement)`), `ShotAnswer`
  (`ShotChosen(position)`) and `ReportAnswer` (`Done`). `Failed` (the call threw or returned `null`) and
  `TimedOut` (over the limit or never returned) are single objects that belong to all three types. A ship
  can therefore never be given where a shot is expected, and `Game` needs no case for a wrong kind.
- **One trust boundary.** The bot guard (`GuardedBot`) is the only adapter from `Bot` to `Player` and the
  only code that catches `Throwable`, maps a returned `null` to `Failed`, measures time and hands
  the bot read-only copies of its list arguments. `Game` has no `try`/`catch`, no clock and no time
  source; an exception thrown by a `Player` is an engine bug and propagates.
- **Rule validity stays in `Game`.** Every `ShipChosen` and `ShotChosen` value is checked by the rules
  core (`FleetPlacement`, `TargetBoard`).
- **Asking is a short loop per phase** (`placeNextShip`, `takeTurn`): `repeat(maxConsecutiveInvalidMoves)`
  times it asks the player and accepts a valid answer. After `Failed` or a rule-invalid answer the same
  player is asked again with equal arguments, computed fresh; `TimedOut` forfeits at once; if every
  answer was invalid the player forfeits. There is no counter variable: the number of attempts is the
  limit, and a new request starts only after the player's previous move was valid, so it always starts
  from zero. `onShotResult` is not a move and is never retried.
- **First shooter.** Drawn once from the injected `Random`, in one function, after both fleets are
  complete. `Game` uses `Random` for nothing else.
- **Events.** `Game` reports perspective-neutral events to a `GameListener` (a `fun interface` with one method, `onEvent`),
  synchronously, when each fact is decided: `ShipPlaced(player, ship)` per accepted ship,
  `ShotFired(shooter, shot)` per valid shot, and `GameOver(result)` once, last. A valid shot is counted
  and `ShotFired` emitted before `onShotResult` is called. `GameOver` carries the `GameResult` that
  `play()` returns. Invalid answers and timeouts emit nothing. The log recorder (`log`) stamps
  each event from the `Clock` on receipt and projects player 1's perspective. `log` may depend on
  `engine`; `engine` never depends on `log`.

## Rejected alternatives

- **`Game` catches exceptions and measures time itself:** the rule "an exception is an invalid move"
  would live in two places, every game-loop test would need threads or clocks, and a test fixture's
  `AssertionError` would be swallowed as an invalid move.
- **A generic `Answer<T>` with one generic move-request function taking `ask` and `isValid` lambdas:**
  the first version. It kept the loop in one place but needed `<T : Any>`, variance and function-typed
  parameters, which the owner found too hard to read for a recruitment task.
- **One shared function for the forfeit rule (`forfeitReason`) called from both loops:** the rule would
  live in one place, but it needs a counter variable and `while (true)`. The owner preferred the two
  short loops; the rule is two lines in each (timeout, then too many invalid answers) and the limit
  comes from `RulesConfig`, so a different limit is still a configuration change.
- **`play()` returns the events and the recorder stamps them afterwards:** every stamp would be the end
  of the game, against spec section 8 (each line carries the time of its event).
- **An observer interface with one method per event:** default methods would silently ignore a new event
  type; with a sealed `GameEvent` an exhaustive `when` in the recorder fails to compile instead.
- **`Game` stamps events from a `Clock`:** makes the loop time-dependent; only the log needs time.
- **A test-only `firstShooter` override:** a production parameter that bypasses the rule under test.

## Consequences

- Game-loop tests use scripted players: no threads, sleeps or clocks. A scripted player throws
  `AssertionError` on an unexpected call, so the test fails rather than the game counting a move.
- `Game` terminates only if every `Player` call returns; the bot guard's hard deadline guarantees it.
- Making a timeout retryable means deleting one `TimedOut` line in each of the two loops in `Game`, but
  the bot guard must then run all calls of one bot on a single worker thread so a retry never overlaps an
  abandoned call. Under the current rules no call follows a timeout.
- The bot guard needs its own tests for exceptions, `null`, timing and argument mutation;
  `Game` tests do not cover them.
- A bug in the bot guard that lets an exception escape crashes the game instead of counting as an
  invalid move.
- The timing model of the bot guard gets its own ADR, now 0005.

## Amendment 2026-12-02

After the review of PR 19 the port no longer uses generics: there is one answer type per call
(`ShipAnswer`, `ShotAnswer`, `ReportAnswer`) and the move-request function with lambda parameters is gone.
The trust boundary, rule validity in `Game`, the single draw and the order of events (`ShotFired` before
`onShotResult`) are unchanged; only their shape changed.

One decision did change: the invalid-move and timeout rule is no longer in a single function but is
written once per phase (`placeNextShip` and `takeTurn`), which is an exception to the "one rule, one
function" guideline of spec section 1, chosen by the owner for readability; spec section 1 now names this
exception. Making a timeout retryable now
means deleting one `TimedOut` line in each of the two loops, plus the single-worker-thread caveat for the
bot guard. The two loops have three `return`s (detekt allows two), so they carry a `@Suppress("ReturnCount")` with the reason.

A second follow-up replaced the `(GameEvent) -> Unit` listener with the `GameListener` `fun interface`, so
the game code has no function-typed parameter at all, and made `takeTurn` check `TimedOut` first, like
`placeNextShip`.

## Amendment 2026-12-02 (ADR 0005)

The bot guard does not check null fields of a returned `ShipPlacement`, `Position` or `Shot`: the contract
data classes reject `null` in their constructors, so the exception happens inside the bot and is `Failed`
(ADR 0005). The guard keeps working after a timeout once the abandoned call has returned, which keeps the
claim above true that a retryable timeout needs only one `TimedOut` line deleted in each loop of `Game`.
