# Battleships

A Kotlin implementation of the battleships game: a rules core, a game engine with a match runner, a
baseline opponent and a tournament bot. The task is described in [docs/TASK.md](docs/TASK.md).

## Scope

The task was estimated at 2-4 hours. I deliberately went wider than that to show the process: a rules
specification, ADRs, TDD and review by agents (see [AI_USAGE.md](AI_USAGE.md)). The minimal version would be
the rules core, the game loop with the bot guard, the log writer and a bot with a density-based shooter.
The rest (the simulations, the measured placement decision of ADR 0006, the validator of the log) is extra.

## Requirements

- JDK 21 (the Gradle toolchain is `jvmToolchain(21)` in `build.gradle.kts`) must be installed; the Gradle wrapper
  (`./gradlew`) downloads Gradle itself.

## Running

| Command | What it does |
|---|---|
| `./gradlew run` | Plays one match: `TournamentBot` (player 1) against `RandomBot` (player 2). Prints the log path and writes `ships-game-yyyyMMdd-HHmmss.log` to the project directory. An existing file of that name is never overwritten: the run then exits with code 1 and keeps the file. |
| `./gradlew check` | ktlint, detekt and the tests. The opt-in simulations are not part of it. |
| `./gradlew simulation [-Pseeds=N]` | Opt-in measurement of the bot's placement, on N paired seeds (default 1000). It is slow and prints its tables to the console. See ADR 0006. |

## Tournament bot

The bot is `jd.mg.ships.bot.TournamentBot`. It has a public no-argument constructor, and the
tournament creates a new instance for each game.

To copy the bot into the tournament engine, take these files:

- `src/main/kotlin/jd/mg/ships/tournament/api/Bot.kt`: the tournament contract, unchanged
- `src/main/kotlin/jd/mg/ships/bot/BotBoard.kt`
- `src/main/kotlin/jd/mg/ships/bot/DensityMap.kt`
- `src/main/kotlin/jd/mg/ships/bot/PlacementPlanner.kt`
- `src/main/kotlin/jd/mg/ships/bot/ShotChooser.kt`
- `src/main/kotlin/jd/mg/ships/bot/ShotKnowledge.kt`
- `src/main/kotlin/jd/mg/ships/bot/TournamentBot.kt`

The bot imports only `jd.mg.ships.tournament.api` and the Kotlin standard library (ADR 0003; the
test `BotIsolationTest` enforces it). It needs no other library. It has a target of at most 50 ms
per call; the engine's limit is 500 ms per move. The bot never throws.

Strategy (ADR 0006):

- Placement: a whole fleet is planned by randomised backtracking, and each call returns the next
  ship of the plan. If the engine disagrees with the plan, the bot re-plans deterministically.
- Shooting: a probability density over all placements of the unsunk ships that still fit the known
  misses and sunk ships.
- Hunt mode: shoot the cell of the highest density, with random tie-breaks.
- Target mode: after a hit, count only the placements that cover an unsunk hit, which finishes the ship.
- Placement stays uniform. The soft placement weights of the source page (vertical, off the columns 1, 5 and 10, grouped) were measured against our own density shooter on 1000 paired seeds and none passed the rule of ADR 0006, so none is in the bot.

## Packages

- `jd.mg.ships`: `App` (the `run` entry point) and `MatchRunner`
- `jd.mg.ships.rules`: the rules core (board, fleet, placement validation, configuration)
- `jd.mg.ships.engine`: the game loop, the bot guard with its time limit, and the events
- `jd.mg.ships.log`: writing the game log; the parser and validator are test code
- `jd.mg.ships.baseline`: `RandomBot`, the opponent
- `jd.mg.ships.bot`: the tournament bot
- `jd.mg.ships.tournament.api`: the tournament contract (`Bot.kt`)

## Documentation

- [docs/TASK.md](docs/TASK.md): the task
- [docs/PLAN.md](docs/PLAN.md): the implementation plan
- [docs/specs/game-rules.md](docs/specs/game-rules.md): the game rules specification
- [docs/adr/](docs/adr/): architecture decisions
- [docs/CODE_STYLE.md](docs/CODE_STYLE.md): code conventions
- [AI_USAGE.md](AI_USAGE.md): how the project was built with an AI agent
- [ships-game-20261202-231529.log](ships-game-20261202-231529.log): a sample log of one match
