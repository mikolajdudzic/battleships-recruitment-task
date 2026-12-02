# ADR 0005: Bot guard timing model: worker thread, elapsed time from an injected TimeSource, hard deadline

- **Status:** Accepted (decision D6 of the plan; reviewed by principal-reviewer, approved by the owner, implemented in PR 22)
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

- **Every bot call runs on a worker thread owned by the guard, one call at a time.** The worker is a
  `ThreadPoolExecutor` with one thread, a daemon thread factory that names its threads, and
  `allowCoreThreadTimeOut(true)` with a short keep-alive. The invariant is "one call of one bot at a
  time" (the caveat of ADR 0004: a retry never overlaps an abandoned call), not "one thread for ever".
  Daemon threads mean an abandoned call never keeps the JVM alive; the keep-alive means a finished game
  leaves no idle threads behind, which matters in the step 7c simulation and in the tests. The guard is
  `AutoCloseable`: `close()` calls `shutdownNow()`, so whoever plays the game (the CLI, step 6) ends the
  worker at once, and an abandoned call is interrupted; the idle time-out is only a safety net. A pool is used
  rather than a hand-written loop because it clears the interrupt flag between tasks: a bot that leaves
  the flag set cannot kill the worker.
- **Elapsed time is measured on the worker thread**, around the bot call only, with the injected
  `kotlin.time.TimeSource` (production: `TimeSource.Monotonic`; tests: the stdlib `TestTimeSource`, which
  the scripted bot advances itself). A call is a timeout when `mark.elapsedNow() > moveTimeLimit`
  (a `Duration`; strictly: exactly 500 ms is allowed). A late answer is discarded, whatever it contains.
  Thread handoff and wake-up are not charged to the bot.
- **A hard deadline stops the caller waiting.** The caller waits on a fresh `Future` per call, in real
  time, for `moveTimeLimit + hangGrace`. `hangGrace` covers scheduling delay between the worker finishing
  and the caller waking; it is not extra time for the bot. It is a constructor parameter of `GuardedBot`
  with a documented default (100 ms), not a part of `RulesConfig`: it is not a rule of the game, and the
  hang test needs a short one.
- **The deadline race.** On `TimeoutException` the caller calls `cancel(true)`. If that returns `false`,
  the task finished just in time and its result is classified by the elapsed time the worker measured; if
  it returns `true`, the answer is `TimedOut` and the call is abandoned (interrupted as a courtesy, never
  relied on). A fresh `Future` per call, never a shared result queue, means a stale late result can never
  reach a later call.
- **State after a timeout.** While an abandoned call is still running the guard answers `TimedOut` to
  every later call without starting work. "Still running" is a volatile flag that the worker sets around
  the bot call, not `!previousFuture.isDone`: a `Future` cancelled by `cancel(true)` is done at once,
  while its bot call may run on (found in the green step). The flag only skips the wait: the single worker
  thread is what prevents overlap, so a call that arrives before the worker has set the flag is queued
  behind the abandoned call and waits out the deadline. If the late call did return, the
  worker is free and the guard works normally. Under the current rules no call follows a timeout; this
  rule is what keeps ADR 0004's claim true that a retryable timeout needs only one `TimedOut` line
  deleted in each loop of `Game`.
- **Catch scope.** The catch-all for `Throwable` wraps only the bot call, on the worker. The caller
  catches only `TimeoutException`. An `InterruptedException` on the caller is not the bot's fault: it
  propagates with the interrupt flag restored and is never mapped to `Failed`.
- **The guard maps outcomes to answers** (`Answers.kt`): a value is `ShipChosen`, `ShotChosen` or `Done`;
  a `Throwable` caught on the worker, or a `null` returned by the bot, is `Failed`; an overrun or a hang is
  `TimedOut`. A late answer that is also an exception is `TimedOut`, not `Failed`: the time rule wins.
  The `null` check is done on the worker, inside the catch-all.
- **Arguments are fresh read-only copies:** `Collections.unmodifiableList(list.toList())`, made on the
  caller before timing starts. A bot that mutates an argument breaks the read-only `List` contract and
  gets an `UnsupportedOperationException`, which is `Failed`. `List.copyOf` is not used: its `contains(null)`
  throws. `Shot`, `Position` and `ShipPlacement` are immutable data classes, so they need no copy.
- **Null fields are not checked by the guard.** The contract types are final Kotlin data classes whose
  public constructor and `copy` reject `null` (the build does not turn off parameter assertions), so plain
  Java cannot build a `ShipPlacement` with a null field: the exception happens inside the bot's call and
  is `Failed`. Only reflection or `Unsafe` can, and a bot that does that is out of scope. ADR 0004 and the
  plan, which said the guard checks null fields, are amended to say so.
- **The guard never uses the log `Clock`** and the game loop never sees time (ADR 0004). The real-time
  wait of the hard deadline is the one place that waits on a real clock; the hang test uses a latch with
  a short `moveTimeLimit` and `hangGrace`, never `sleep`, and releases the latch in a `finally`.
- **Exit.** The guard does not stop the JVM, and nothing may call it after `close()`. The CLI (step 6) ends with `exitProcess`, which ends the
  daemon threads (D6).

## Rejected alternatives

- **Measure on the calling thread (`submit` then `elapsedNow()` after `future.get`):** with the injected
  time source this would be just as deterministic to test. It is rejected because thread handoff and
  wake-up would count against the bot, and a late answer would be hard to tell from a hang.
- **Measure only on the worker, with no hard deadline:** a hanging bot would hang the game and the
  program, against spec section 6.
- **A fresh thread per call:** an abandoned call could still be running when a retry starts, so two calls
  of one bot would overlap and a bot with state could be corrupted. It would also make a retryable timeout
  (ADR 0004) unsafe.
- **A hand-written worker loop on `queue.take()`:** a bot that leaves the interrupt flag set would make
  `take()` throw and kill the worker.
- **An own `TimeSource` interface returning nanoseconds:** it clashes with the stdlib names and invites
  unit mistakes; `moveTimeLimit` is already a `Duration`.
- **`Thread.stop` or cancelling the bot by force:** removed from modern JVMs and unsafe; interruption is a
  courtesy only.
- **A kill-able subprocess per bot:** the only real isolation, but the bot must be copyable into the
  organiser's engine and run in its JVM; out of scope for a recruitment task.
- **`kotlinx.coroutines` with `withTimeout`:** cannot cancel blocking or CPU-bound Java code, and adds a
  library, which the tournament engine does not have.
- **`hangGrace` in `RulesConfig`:** it is not a rule of the game.
- **Answering `TimedOut` to every call after any timeout:** the first draft. It would make a retryable
  timeout a change in the guard as well as in `Game`, although the worker is free again once the late
  call has returned.

## Consequences

- Timing tests use the stdlib `TestTimeSource`, which the scripted bot advances by 500 or 501 ms: no
  sleeps. The one hang test runs in real time on a latch, with short limits of its own.
- Tests also cover: a valid answer and an exception after 501 ms are both `TimedOut`; a bot that leaves
  the interrupt flag set does not break the next call; a call after a hang never reaches the bot; calls
  never overlap and the worker is a daemon thread; `null` returned from `placeShip` and `chooseShot` and a
  `ShipPlacement` built with a null field. The last two need a Java test bot in
  `src/test/java/jd/mg/ships/engine/`, because Kotlin cannot return `null` from a non-null function.
- An abandoned bot call can run on until the JVM exits, using CPU. The program is still correct: the game
  is over, the log is written, `exitProcess` ends the run.
- A bot that holds a lock the engine also needs would be a problem, but the engine shares no lock with a
  bot.
- A bot that catches `InterruptedException` and carries on is still abandoned; it cannot affect the
  result.
- **Not covered:** constructing the bot. `GuardedBot` receives a `Bot` instance. A constructor that throws
  or hangs is the caller's problem (step 6 builds our own bots only); spec section 6 says so. The
  tournament engine's own handling of such a bot is not ours.
