# ADR 0003: Package structure, contract types in the core, bot isolation by import test

- **Status:** Accepted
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
- **The core uses the contract types as value types** (`Position`, `Ship`, `Shot`, and so on).
  The core depends only on `tournament.api` and the stdlib, so it needs no copies of these
  types and no mapping layer.
- **Bot isolation is enforced by a test**, not by a source set. A test scans the imports of
  every file under `jd/mg/ships/bot/**` and fails on any import except
  `jd.mg.ships.tournament.api`, `kotlin.*` and the few JDK packages named in the test
  (which `java.*` packages are allowed is decided with that test).
- This ADR **replaces** the separate source set announced in ADR 0001.

## Rejected alternatives

- **A separate source set or Gradle module for the bot:** more build configuration for the
  same guarantee, and `Bot.kt` would have to be shared between source sets or moved, which
  the contract forbids.
- **Own domain types in the core, mapped to the contract at the edges:** doubles the
  types and adds mapping code and its bugs, with no benefit while the contract is frozen.
- **Moving `Bot.kt` to a shared module:** breaks the frozen package and path.

## Consequences

- The isolation rule is only as good as the import test; the test must cover every file
  under the bot package, including new ones.
- A change to the contract types would touch the core as well. The contract is frozen, so
  this is accepted.
- The core and the bot both see the contract, but the bot never sees the core. A rule that
  exists on both sides (adjacency, board constants) is kept in step by the agreement test
  from ADR 0002.
