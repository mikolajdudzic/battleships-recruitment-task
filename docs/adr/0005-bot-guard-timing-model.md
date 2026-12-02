# ADR 0005: Bot guard timing model: worker thread, elapsed time from an injected TimeSource, hard deadline

- **Status:** Proposed (decision D6 of the plan, awaiting review and approval)
- **Date:** 2026-12-02

## Context

[ADR 0004](0004-game-loop-port-and-trust-boundary.md) makes the bot guard (`GuardedBot`, step 3) the only
adapter from `Bot` to the engine's `Player` port and the only trust boundary. Section 6 of the
[game rules](../specs/game-rules.md) says what it must guarantee:

- more than `moveTimeLimit` (500 ms) for one call is a loss, whatever the call returned;
- a call that never returns is also a timeout, and the program still finishes and exits;
- an exception (any `Throwable`) or a `null` is `Failed`;
- the bot gets fresh read-only copies of its lists.

Two things pull against each other. The limit is on *real elapsed time*, but a test that waits 500 ms per
case is slow and flaky, and a test of "exactly 500 ms is fine, 501 ms is a timeout" cannot be written with
real sleeps. And a bot that never returns cannot be stopped on the JVM, so the guard must give up on it
without help from the bot.

## Decision

- **Every bot call runs on a worker thread owned by the guard.** One worker per `GuardedBot`, so all calls
  of one bot run one after another on one thread (the caveat of ADR 0004: a retry never overlaps an
  abandoned call). The thread is a **daemon** thread, so an abandoned call never keeps the JVM alive.
- **Elapsed time is measured on the worker thread**, around the bot call only, from an injected
  `TimeSource` (`fun interface`, one method returning nanoseconds; the production one is `System.nanoTime`).
  The handoff between threads is therefore not charged to the bot. A call is a timeout when
  `elapsed > moveTimeLimit` (strictly: exactly 500 ms is allowed). A late answer is discarded, whatever
  it contains.
- **A hard deadline stops the caller waiting.** The calling thread waits for the worker's result with a
  real-time timeout of `moveTimeLimit + hangGrace`. When it expires, the answer is `TimedOut`, the call is
  abandoned (interrupted as a courtesy, never relied on) and the guard answers `TimedOut` to every later
  call without starting new work. `hangGrace` (a constant of the guard, not a rule) covers scheduling
  delay between the worker finishing and the caller waking; it is not extra time for the bot.
- **The guard maps outcomes to answers** (`Answers.kt`): a value is `ShipChosen`, `ShotChosen` or `Done`;
  a `Throwable` caught on the worker, or a `null`, is `Failed`; an overrun or a hang is `TimedOut`. A late
  answer that is also an exception is `TimedOut`, not `Failed`: the time rule wins.
- **Arguments are fresh read-only copies:** `Collections.unmodifiableList(list.toList())`. A bot that
  mutates an argument gets an `UnsupportedOperationException`, which is `Failed`. `Shot`, `Position` and
  `ShipPlacement` are immutable data classes, so they need no copy.
- **Null fields.** The contract types are Kotlin data classes whose constructors reject `null`, so a Java
  bot cannot build a `ShipPlacement` with a null field: the exception happens inside the bot's call and is
  `Failed`. The guard only checks the returned object itself for `null`.
- **The guard never uses the log `Clock`** and the game loop never sees time (ADR 0004). The real time of
  the hard deadline is the one place that waits on a real clock; tests for it use a latch, with a short
  `moveTimeLimit` and `hangGrace`, and never `sleep`.
- **Exit.** The guard does not stop the JVM. The CLI (step 6) ends with `exitProcess`, which ends the
  daemon threads (D8).

## Rejected alternatives

- **Measure on the calling thread (`submit` then `future.get(timeout)` only):** the limit would include
  thread handoff and queueing, the 500/501 ms boundary could only be tested with real sleeps, and a late
  answer would be indistinguishable from a hang.
- **Measure only on the worker, with no hard deadline:** a hanging bot would hang the game and the
  program, against spec section 6.
- **A fresh thread per call:** an abandoned call could still be running when a retry starts, so two calls
  of one bot would overlap and a bot with state could be corrupted. It would also make a retryable timeout
  (ADR 0004) unsafe.
- **`Thread.stop` or cancelling the bot by force:** removed from modern JVMs and unsafe; interruption is a
  courtesy only.
- **A kill-able subprocess per bot:** the only real isolation, but the bot must be copyable into the
  organiser's engine and run in its JVM; out of scope for a recruitment task.
- **`kotlinx.coroutines` with `withTimeout`:** cannot cancel blocking or CPU-bound Java code, and adds a
  library, which the tournament engine does not have.
- **`hangGrace` in `RulesConfig`:** it is an implementation detail of the guard, not a rule of the game.

## Consequences

- Timing tests use a `TestTimeSource` that the scripted bot advances itself by 500 or 501 ms: no sleeps.
  The one hang test runs in real time on a latch and takes about `moveTimeLimit + hangGrace` of the test's
  own short limits.
- An abandoned bot call can run on until the JVM exits, using CPU. The program is still correct: the game
  is over, the log is written, `exitProcess` ends the run.
- A bot that holds a lock the engine also needs would be a problem, but the engine shares no lock with a
  bot.
- A bot that catches `InterruptedException` and carries on is still abandoned; it cannot affect the
  result.
- Making a timeout retryable (a live change) means deleting one `TimedOut` line in each loop of `Game` and
  letting the guard keep working after a timeout; the single worker thread then has to be free again, so
  the guard would need to wait for the abandoned call or replace the worker. That is a larger change than
  in `Game` alone, and is the price of the safe choice above.
- **Not covered:** constructing the bot. `GuardedBot` receives a `Bot` instance. A constructor that throws
  or hangs is the caller's problem (step 6 builds our own bots only). The tournament engine's own handling
  of such a bot is not ours.
