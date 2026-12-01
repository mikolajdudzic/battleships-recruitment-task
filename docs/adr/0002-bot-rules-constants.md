# ADR 0002: Bot rules constants separate from the engine rules configuration

- **Status:** Accepted
- **Date:** 2026-12-01

## Context

The bot package may depend only on `jd.mg.ships.tournament.api` and the Kotlin stdlib, so
it can be copied into the organiser's engine (ADR 0001, section 7 of the
[game rules](../specs/game-rules.md)). The engine keeps the rules in one configuration
object (board size, fleet, limits).

`placeShip` receives `ownFleet` and `remainingShipSizes`, but **no board size**, and all
ships are placed before the first `chooseShot`. The bot therefore has no way to learn the
board size from the engine in time to place its ships. The technical interview also
includes a live code change, which may well be a change of a rule such as the board size.

## Decision

- The bot package keeps its **own constants** for the board (width and height) and the
  adjacency rule. They live in one place inside the bot package.
- The bot takes the **fleet** from `remainingShipSizes` at its first `placeShip`, so a
  change of the fleet needs no edit in the bot.
- The engine keeps its own rules configuration. It never imports the bot's constants.
- A test asserts that the bot's constants agree with the engine's default rules
  configuration. After a rules change that test fails until both sides are updated.

## Rejected alternatives

- **The bot imports the engine's configuration:** breaks portability. The bot could not be
  copied into the organiser's engine.
- **The bot infers the board size from `availablePositions`:** that first arrives with
  `chooseShot`, after placement. A bot that places ships on a wrong board size loses by
  three invalid moves.
- **The engine imports the bot's constants:** inverts the dependency. The engine would
  depend on a component it must not trust.
- **A shared module for the rules:** a second Gradle module is out of scope (ADR 0001) and
  the shared code would still have to be copied with the bot.

## Consequences

- A rules change touches two places: the engine configuration and the bot constants. The
  agreement test turns forgetting one of them into a failing build.
- Changing the fleet is free for the bot.
- The adjacency rule exists twice, once in the engine's validation and once in the bot's
  planning. Both follow section 3.2 of the rules spec, and tests of both use the same
  placement examples.
