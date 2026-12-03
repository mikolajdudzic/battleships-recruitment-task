# ADR 0003: Package structure, contract types in the core, bot isolation by import test

- **Status:** Accepted (log package amended 2026-12-02, see the note at the end)
- **Date:** 2026-12-01

## Context

The organiser's contract (`Bot.kt`, package `jd.mg.ships.tournament.api`) must stay
untouched, including its file path. The tournament bot may depend only on that package and
the Kotlin stdlib so it can be copied into the organiser's engine (ADR 0001, ADR 0002).
ADR 0001 announced a separate source set to enforce this. The rules core also needs
positions, ships and shot results, which the contract already defines.

## Decision

- **One source set, packages by responsibility** (all under `src/main/kotlin`):
  `jd.mg.ships` (`App.kt`), `rules` (pure rules core), `engine` (game loop, bot guard),
  `log` (writer, parser, validator), `baseline` (opponent bot), `bot` (tournament bot) and
  `tournament.api` (`Bot.kt`, unchanged).
- **The core uses the contract types as value types** (`Position`, `Direction`,
  `ShipPlacement`, `ShotResult`, `Shot`). The core depends only on `tournament.api` and the
  stdlib, so it needs no copies of these types and no mapping layer. The dependency
  direction is `engine`, `log` and `baseline` → `rules` → `tournament.api`; `rules` never
  imports from the other packages.
- **Bot isolation is enforced by a test**, not by a source set. A test scans every file under
  `src/main/kotlin/jd/mg/ships/bot/**` (not `src/test`) and fails on any import except
  `jd.mg.ships.tournament.api` and `kotlin.*`. It also checks that each file declares the
  package `jd.mg.ships.bot` and that the text of the file contains no `jd.mg.ships.`
  reference other than `tournament.api` and `bot`, which catches fully-qualified names. A
  `java.*` import is not allowed until this ADR and spec section 7 are amended. The same
  test scans `src/main/kotlin/jd/mg/ships/rules/**` and additionally allows `jd.mg.ships.rules`.
- This ADR **replaces** the separate source set announced in ADR 0001.

## Rejected alternatives

- **A separate source set or Gradle module for the bot:** the compiler would enforce
  isolation, a stronger guarantee than the import test (the test cannot see default
  imports). We accept the weaker guarantee on purpose: it costs less build configuration, and
  `Bot.kt` would have to be shared between source sets or moved, which the contract forbids.
- **Own domain types in the core, mapped to the contract at the edges:** doubles the
  types and adds mapping code and its bugs, with no benefit while the contract is frozen.

## Consequences

- The isolation rule is only as good as the import test; the test must cover every file
  under the bot package, including new ones.
- A change to the contract types would touch the core as well. The contract is frozen, so
  this is accepted.
- The core and the bot both see the contract, but the bot never sees the core. A rule that
  exists on both sides is kept in step as ADR 0002 describes: board constants by the
  agreement test, adjacency by shared placement examples.

## Amendment 2026-12-02 (D15)

Only the log writer lives in `src/main/kotlin/jd/mg/ships/log`. The parser and validator moved to
`src/test/kotlin` under the same package, because nothing but tests reads a log back (D15); the
one-source-set decision above is otherwise unchanged.
