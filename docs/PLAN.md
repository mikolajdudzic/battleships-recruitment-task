# Implementation plan

- **Status:** Draft, awaiting approval of decisions
- **Date:** 2026-12-01

## Principles
- Cycle for each step: API skeleton with `TODO()` → red tests from the spec (test-writer) → runner confirms red for the right reason (NotImplementedError or assertion, not a compilation error) → logic to green (architect or implementer; they do not change tests, contradictions with the spec are reported) → refactor → pre-commit-reviewer → commit and PR (chores).
- Commits in a PR: skeleton, red tests, logic, optionally refactor. Red commits disappear on squash.
- Type of test commits on the feat/* branch is `feat:` (git-naming requirement); `test:` only for PRs that are purely tests.
- Size: up to approx. 300 lines of production code per PR; tests and logic in the same PR.
- Golden logs are written by hand from the spec (§8, §11), never generated from the code.
- Bot.kt is not moved (frozen contract: package, names, signatures and file path).

## Packages
| Package | Directory | Contents |
|---|---|---|
| jd.mg.ships | src/main/kotlin | App.kt (matching mainClass jd.mg.ships.AppKt) |
| jd.mg.ships.rules | src/main/kotlin | pure rules core, depends only on tournament.api and stdlib |
| jd.mg.ships.engine | src/main/kotlin | game loop, bot guard |
| jd.mg.ships.log | src/main/kotlin | log writing; the parser and validator live in src/test/kotlin (same package) |
| jd.mg.ships.baseline | src/main/kotlin | baseline bot (opponent) |
| jd.mg.ships.bot | src/main/kotlin | tournament bot; depends only on tournament.api and stdlib; isolation enforced by an import-scanning test over jd/mg/ships/bot/** |
| jd.mg.ships.tournament.api | src/main/kotlin | Bot.kt unchanged |

## Steps
0. ADR 0003: package structure, contract types as value types in the core, bot isolation through an import test. ADR 0003 explicitly replaces the separate bot source set announced in ADR 0001 (decision D1: Bot.kt stays in place, isolation by import test). Spec rewrite to a rectangular board: §1 and §3.2 use `x in 0 until boardWidth` and `y in 0 until boardHeight` instead of the 10x10 square, "0..9" or "at most the board dimension"; configuration validation `1 <= size <= max(width, height)`. Spec fixes: order of remainingShipSizes (§3.3 vs §6, D3) and the onShotResult callback after the winning shot (D4); status of D3 and D4 stays pending approval until approved. Texts of D7 and D8 in spec §8 are added before steps 4a and 6 at the latest. Review by principal-reviewer. Separate PR of type docs on its own branch `docs/<kebab>`, merged before step 1a.
1a. Core: configuration and placement validation (branch feat/rules-placement, approx. 120 lines of code and 250 tests). RulesConfig (boardWidth, boardHeight, fleet, moveTimeLimit, maxConsecutiveInvalidMoves; constants in companion object) with self-validation (empty fleet, size < 1 or size > max(width, height), limits <= 0); field `fleet: List<Int>` with duplicates (default in descending order: 5,4,4,3,3,3,2,2,2,2); class Geometry(config) (shipCellList, edgeNeighbourList returning only on-board cells, isOnBoard, allPositionList); class PlacementValidation(config) (validatePlacement and separate functions isSizeRemaining, fitsOnBoard, overlapsAny, sharesEdgeWithAny; each rule in one function); FleetPlacement (placement phase state: accepted ships and remaining sizes); `remainingShipSizeList(accepted)` returning sizes in the order from configuration. `RulesConfig.maxShipSize` is the longest ship of the fleet. Tests: at least one non-square configuration (e.g. 6x4) for isOnBoard, shipCellList, fitsOnBoard and the row-by-row order of allPositionList.
1b. Core: shots and end of game (branch feat/rules-shots, approx. 130 lines of code and 250 tests). TargetBoard (shoot, isFleetSunk); one shot-validity function (position on the board and not yet shot), with `unshotPositionList` computed through it, row by row; `shoot` returns `Shot` from tournament.api with `sunkShip` set only on SUNK and containing the shot position; `PlayerId` (PLAYER_1, PLAYER_2, `opponent`); the turn passes after every valid shot (spec 4 rule 4) through `PlayerId.opponent`. Tests: at least one non-square configuration (e.g. 6x4) for the row-by-row order of unshotPositionList; a scripted game on a 5x3 board with fleet [2] (the golden log from §11 comes with the log writer in 4a).
2. Game loop (feat/game-loop, approx. 220, design in ADR 0004): Game, Player, ShipAnswer, ShotAnswer and ReportAnswer (`ShipChosen`, `ShotChosen`, `Done`; `Failed` and `TimedOut` shared), GameEvent listener, a short `repeat` loop per phase for the invalid-move and timeout rule, forfeits, drawing the first shooter, no compensating shot. Tests on scripted players, including that the shooter alternates after MISS, HIT and SUNK alike (spec 4 rule 4, 9.2).
3. Bot guard (feat/bot-guard, approx. 120): GuardedBot, time measurement with the injected `kotlin.time.TimeSource` on a worker thread (daemon `ThreadPoolExecutor`, one call at a time), hard deadline `moveTimeLimit + hangGrace` (constructor parameter, default 100 ms). Before implementation ADR 0005 (timing model) and review by principal-reviewer. Stdlib `TestTimeSource` (500 and 501 ms) without sleep; hang test on a latch in real time; a Java test bot in `src/test/java` for `null` returns.
4a. Log writing (feat/game-log-writer, approx. 100): LogFormat, GameLogRecorder, GameLogFileWriter, golden logs from forfeits and a small match.
4b. Log parser and validator (feat/game-log-validator): test code only, in `src/test/kotlin` (D15). Replay uses the rules core, so a rule change carries over to the validator. A simulation test plays seeded random games, including forfeits, through the real `Game` and `GameLogRecorder` and validates every log.
5. Baseline bot (feat/baseline-bot, approx. 80): RandomBot, random placement using validatePlacement, planned for the whole fleet so a dense board cannot dead-end it. Shooting is purely random (decided by the owner): it ignores every result and never hunts after a hit.
6. CLI (feat/cli-app, approx. 80): ./gradlew run plays one match, writes the log, ends with exitProcess. `MatchRunner` holds everything that can be tested (bots, clock, random, directory and streams are injected); `main` is one line.
7. Tournament bot (in parallel from step 0; class name jd.mg.ships.bot.TournamentBot, public no-arg constructor):
   - 7a placement (approx. 150, ADR 0006): backtracking with uniform draws, a deterministic re-plan from `ownFleet` instead of a fixed layout, retry handling, board constants matching ADR 0002 (test that the constants match RulesConfig.DEFAULT), and `chooseShot` returning a random available cell so `TournamentBot` is playable and `MatchRunner` switches player 1 to it.
   - 7b shooting (approx. 250, two PRs: the density with hunt and the import-scan test of ADR 0003 (7b-1), then target (7b-2); ADR 0006): hunt/target with probability density, deductions from §5 only along edges; design reviewed by principal-reviewer (done for ADR 0006).
   - 7c simulation (ADR 0006): many seeds, move correctness, time below 50 ms, win percentage, and the measurement of the soft placement weights against our own density shooter (mean shots on at least 1000 paired seeds; a weight stays only if it wins by more than two standard errors). The measurement harness is test code (branch `test/bot-simulation`); the weights are production code behind constants in a separate PR (branch `feat/bot-placement-weights`), after the harness.
8. Closing: README (full bot class name and files to copy, including Bot.kt at its current path), AI_USAGE.md, sample log in the root, ./gradlew check, final review by principal-reviewer.

Order: 0 → 1a → 1b → 2 → {3, 4a, 5} → 4b → 6, 7b-1 and 7b-2 are merged; 7a is in review; next 7c, then 8.

## Delivery
- PR 1: this plan, from branch `docs/implementation-plan`.
- Each following step is its own PR, branched from the current `main`, on the branch named in its step above (e.g. `feat/rules-placement`). Step 0 is a docs PR on its own branch `docs/<kebab>`, merged before step 1a.

## Risks when changing rules live
- The bot has its own board constants and a duplicate of the adjacency rule (ADR 0002): a change requires editing in two places, and the compatibility test enforces it.
- The log validator must take the next shooter from `PlayerId.opponent` in the core, like the game loop, so the turn rule is not duplicated.
- Detekt: TooManyFunctions (11 per file), MagicNumber; to check whether NotImplementedDeclaration does not flag skeletons with TODO().
- The bot is written in Java: a `null` return reaches the guard and is `Failed`; null fields cannot be built, because the contract data classes reject them (ADR 0005).

## Decisions
| # | Decision | Status |
|---|---|---|
| D1 | Bot.kt stays in place; bot isolation by an import-scanning test (no source sets) | approved |
| D2 | Core uses types from tournament.api as value types | approved |
| D3 | remainingShipSizes in the order from configuration, spec fix | pending approval |
| D4 | Timeout and exception in onShotResult after the winning shot do not change the result | approved |
| D5 | boardWidth and boardHeight instead of boardSize | approved |
| D6 | Timeout model: injected `kotlin.time.TimeSource`, measurement on a worker thread, hard deadline, daemon thread, exitProcess (ADR 0005) | approved |
| D7 | Log with timestamps at the moment of the event, written once at the end, file name from the instant of the first line | approved |
| D8 | Exit code 0 for every played match; on log name collision an error and exit code 1 (the error is in the log writer, the exit code in the CLI, step 6) | approved |
| D9 | No kotest; property tests as seeded loops | approved |
| D10 | Classes jd.mg.ships.bot.TournamentBot and jd.mg.ships.baseline.RandomBot | pending approval |
| D11 | Review of the plan by principal-reviewer before step 1 | approved |
| D12 | Split of step 1 into 1a and 1b (and of 7b into two PRs) | approved |
| D13 | Functions internal in the skeleton, because the tests call them | approved |
| D14 | Commits of tests on feat/* have type feat: | approved |
| D15 | The log parser and validator are test code, not part of the delivered program (the task asks for no validator) | approved |
| D16 | Strategy of the tournament bot: soft placement preferences from the owner's source page, hunt/target with a probability density for shooting (ADR 0006) | pending approval |

## Changes

Changes to this plan made after its first version are appended here, newest last.
Each entry: date, what changed, why.

- 2026-12-01: incorporated principal-reviewer findings 1-4 (spec alignment with boardWidth/boardHeight, step 1a/1b signatures, non-square test requirement, delivery order). Remaining non-blocking review findings (step order with step 7, ADR 0004 before step 2, import-scan test ownership, differential test for the duplicated neighbour rule, junit-jupiter-params, NotImplementedDeclaration, java.* in the bot, timestamp monotonicity, CI performance limit) are pending user decisions.
- 2026-12-01: step 1a API changed after the owner's review of PR 16: the rules configuration is held by the classes `Geometry(config)` and `PlacementValidation(config)` instead of being a function parameter; list-returning functions end with `List` (docs/CODE_STYLE.md); `edgeNeighbourList` returns only on-board cells; `RulesConfig.maxShipSize` is derived from the fleet. Step 1b follows the same conventions.
- 2026-12-01: step 1b after the owner's review of PR 17: no `Turns`, no `grantsExtraShot`. The rules grant no extra shot, so the next shooter is `shooter.opponent` (`PlayerId.opponent`) and the game loop in step 2 uses it directly.
- 2026-12-01: step 2 design reviewed by principal-reviewer before any code. D4 approved by the owner. Spec section 6 now says what happens to a valid, non-winning shot whose `onShotResult` times out (the shot is logged and counted, then the shooter loses). ADR 0004 records the `Player`/`Answer` port, the bot guard as the only trust boundary and the event listener for the log; the timing model of step 3 moves to ADR 0005. `MoveAnswer` is renamed `Answer`.
- 2026-12-02: step 2 after the owner's review of PR 19: no generics and no function-typed parameters in the game loop. each call has its own non-generic answer type (`ShipAnswer`, `ShotAnswer`, `ReportAnswer`), the generic `requestMove` is replaced by a short `repeat(maxConsecutiveInvalidMoves)` loop per phase (ADR 0004 amended); `detekt.yml` allowed three returns per function (replaced by a local `@Suppress`, see the next entry). Map-valued names end in `Map`; locals of non-obvious types are written with their type (docs/CODE_STYLE.md).
- 2026-12-02: follow-up to step 2 after the owner's second review: the event listener is the `GameListener` `fun interface` instead of a function type, `takeTurn` checks `TimedOut` first like `placeNextShip`, and the two retry loops use `@Suppress("ReturnCount")` instead of a project-wide `ReturnCount: 3` in `detekt.yml` (ADR 0004 amended again). Spec section 1 names the two-loop retry rule as an exception to "one rule, one function".
- 2026-12-02: step 3 design reviewed by principal-reviewer before any code (approve with changes). ADR 0005 uses the stdlib `TimeSource`/`TestTimeSource`, a `ThreadPoolExecutor` worker with idle time-out, a fresh `Future` per call, `hangGrace` as a constructor parameter, and no null-field check (the contract classes reject null). Null returns are tested with a Java test bot. Spec section 6 says who constructs the bot.
- 2026-12-02: step 3 green step: ADR 0005 tracks a still-running abandoned call with a volatile flag set by the worker around the bot call, not with `Future.isDone` (a cancelled `Future` is done at once while its bot call runs on). The decision itself is unchanged.
- 2026-12-02: step 3 after the owner's review of PR 22: `GuardedBot` is `AutoCloseable` (`close()` ends the worker with `shutdownNow()`; the idle time-out stays as a safety net), and one generic `BotCall<A>` replaces the three call classes (the only generic of the project; CODE_STYLE and ADR 0005 amended).
- 2026-12-02: the generic `BotCall<A>` of the previous entry is withdrawn after the owner's second look at PR 22: it cost readability. `GuardedBot` has three small call classes again (`ShipCall`, `ShotCall`, `ReportCall`), repeating a few lines as CODE_STYLE prefers; `close()` stays. CODE_STYLE has no generic exception.
- 2026-12-02: D6 approved by the owner; ADR 0005 is Accepted. The bot guard is merged (PR 22), with `close()` and three call classes as described in the entries above.
- 2026-12-02: D7 and D8 approved by the owner with the merge of PR 24 (log writer). The writer throws `FileAlreadyExistsException` on a name collision; the exit code 1 is implemented in the CLI, step 6.
- 2026-12-02: step 4b (log parser and validator): spec 8.1 got [Interpretation] bullets for what the validator does where 8.1 is silent: a syntax error is the only problem reported; a forfeit during placement is an incomplete fleet with no shot lines (player 1 incomplete means `loss`, player 2 incomplete means `win`); an incomplete fleet with shots is a fleet mismatch; time stamps are compared as times of day, so a log that crosses midnight is reported as decreasing. The validator replays with `FleetPlacement`, `TargetBoard` and `PlayerId.opponent`; it holds no rule of its own. The sample log is copied to `src/test/resources/sample/`.
- 2026-12-02: after the owner's review of PR 26 ("in business logic validation is unnecessary, only in tests"): the log parser and validator move from `src/main` to `src/test` (D15), and `GameLogSimulationTest` validates the logs of seeded random games, with and without forfeits, so the validator checks the engine and the writer instead of being unused code. The checks of spec 8.1 are unchanged.
- 2026-12-02: step 5 (baseline bot): the owner chose a purely random shooting strategy, so `RandomBot` picks a random available position and ignores `onShotResult`. Placement plans the whole remaining fleet at random (up to 100 tries) before returning one ship, because a greedy random fleet can dead-end (spec 3). D10 (class names) is still pending approval.
- 2026-12-02: step 6 (CLI): `MatchRunner` takes both bots as `Bot` parameters, so tests inject scripted, throwing and hanging bots and step 7 swaps `RandomBot` for `TournamentBot` in one place (player 1 is `RandomBot` until then). Exit codes: 0 for every played match, 1 when the log file already exists (D8), 2 for any other `IOException` while writing the log (a missing directory, a full disk); a write that fails half way can leave a partial file, and the next run then exits with 1. The path of the written log is printed on stdout, errors go to stderr. The guards are closed in a `finally` and `main` ends with `exitProcess`, so an abandoned bot call cannot keep the JVM alive (ADR 0005).
- 2026-12-02: step 7 design: the owner chose the page "How to Win at Battleship" (instructables.com) as the source of the strategy. It is advice for play against humans and has no shooting algorithm, so ADR 0006 takes its placement tips as soft weights (vertical, off the columns 1, 5, 10, grouped without a shared edge, empty space) and its "shoot the middle of the gap" as motivation for a probability density with hunt and target. principal-reviewer judged the design (go with changes): the fixed fallback layout is replaced by a deterministic re-plan from `ownFleet`; the weights are measured against our own density shooter, because they cannot show against `RandomBot`; the hunt prior is dropped; retry rules, per-size counts in the density, a non-square `BotBoard`, one neighbour function and a soundness property test are required; 7a gets the import-scan test and uniform draws, the weights come in 7c. D16 added, pending approval.
- 2026-12-02: step 7b-2 (target mode): `ShotChooser` counts only the placements that cover an unsunk hit (`DensityMap.targetCountMap`) and falls back to the hunt density when no available cell gets a positive target count (wider than "no placement covers a hit": a hit whose covering placements contain only shot cells would otherwise give a random answer). Tests of the target mode are commits of type feat (D14).
- 2026-12-02: step 7a (`TournamentBot`): public no-arg and `Random` constructors plus an internal `(BotBoard, Random)` one (`BotBoard` is internal, so the primary constructor cannot have it as a default). `PlacementPlanner` plans the whole fleet by randomised backtracking with uniform draws (weights come in 7c), re-plans deterministically from `ownFleet` after a disagreement or a retry, excludes every rejected answer, and never throws. Node limits 300 and 2000 keep the no-completion worst case under 50 ms; on dense non-default boards the bounded search can miss a completion (ADR 0006). `MatchRunner` defaults player 1 to `TournamentBot` (it ignores `config`'s board, ADR 0002); player 2 stays `RandomBot`. The `BotBoard` against `RulesConfig.DEFAULT` agreement test already existed (7b-1). `BotBoard.fits` no longer overflows for absurd ship sizes.
