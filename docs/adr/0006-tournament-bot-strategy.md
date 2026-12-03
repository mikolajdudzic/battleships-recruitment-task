# ADR 0006: Strategy of the tournament bot

- **Status:** Accepted (reviewed by principal-reviewer, approved by the owner; the placement weights were measured and none was kept, placement stays uniform)
- **Date:** 2026-12-02

## Context

The owner chose [How to Win at Battleship](https://www.instructables.com/How-to-Win-at-Battleship/)
as the source of the strategy. The page teaches **psychology against a human opponent**; it has
no algorithm. Its tips, numbered as in the page:

- Placement tips: (1) avoid columns 1, 5 and 10, the most guessed; (2) avoid cells that are
  easy to say (B2, J9); (3) prefer hard-to-say cells (H8, I2); (4) place mostly vertically, with
  one or two small ships horizontal; (5) keep ships in a close group, without a shared edge
  (a corner is fine); (6) leave empty space.
- Shooting tips: the reverse of the placement tips; expect mostly horizontal ships; look for
  patterns and symmetry; in a gap shoot the **middle** of the space a ship could still fit in
  (the page's example: a carrier between B1 and B7, shoot B4 or B5).

The page does **not** cover parity (checkerboard) search, what to do after a hit (orientation,
neighbours, finishing a ship), or any rule detail. The opponent in the tournament is another
bot, whose habits we do not know, so a psychological edge is unproven.

The rules limit the design (spec 3, 5, 7, 8): a hit does not say which ship it belongs to,
deductions only along edges, the fleet comes from `remainingShipSizes`, the board size is a
constant in the bot (ADR 0002), at most 50 ms per call, never throws, a retry must differ from
the invalid answer.

## Decision

### Placement

**Outcome of the measurement:** the weights below were measured (see "Measuring the soft weights"), none was
adopted, and the bot draws its placements uniformly. The rest of this section is the design that
was measured.

The page's tips 1, 4, 5 and 6 are **soft weights** in the draw of candidates, never hard rules:
the board is dense, and the invariant of spec 3.3 comes first. Tips 2 and 3 have no objective
definition and are not implemented.

1. **Plan.** At the first call the bot plans the whole fleet by randomised backtracking with a
   node limit. Each call returns the next ship of the plan. Candidates of a ship are drawn by
   weight:
   - a vertical ship weighs more than a horizontal one (tip 4); a cap of at most two horizontal
     ships is a tendency of the weights, not a filter;
   - cells in the first, the middle and the last column weigh less (tip 1); the columns are
     derived from the width (`0`, `(width - 1) / 2`, `width - 1`), not written as literals;
   - a ship weighs more when a cell of it is at Chebyshev distance 1 (a corner touch) or 2 (one
     empty cell between) from a planned cell, which groups ships (tip 5); edge contact stays
     forbidden by the rules, and the empty space of tip 6 is what grouping leaves, with no
     weight of its own.
   The weights are constants in one place and can be set to neutral.
2. **Re-plan.** If `ownFleet` does not continue the plan, or a call is a retry, the bot plans
   again from `ownFleet` with a **deterministic search**: no weights, a fixed candidate order
   and its own node limit. Every placement rejected so far is excluded from all later plans, not
   only the last one. If that search also fails, the answer is any valid placement of any
   remaining size (spec 7), and if none exists an arbitrary placement that the engine will reject
   (this last answer is not a layout and carries no guarantee).
   The node limits are 300 for the randomised plan and 2000 for the deterministic search (a worst
   case with no completion stays under 50 ms, spec 7). They are bounded on purpose: on a dense
   board that is not the default one (for example six ships of size 3 on 9 x 4) the deterministic
   search can miss a completion after a rejected answer, in about 3 % of the seeds. The default
   10 x 10 board did not fail in 5000 runs. The search keeps one mutable counter array of blocked
   cells, local to a search and restored on backtrack; it builds no result.
3. **No guarantee for an arbitrary `ownFleet`.** A complete fleet that contains accepted ships
   we did not plan cannot always be found. In practice the plan of the first call is followed,
   so a re-plan happens only when the engine disagrees with our model of the rules. There is no
   hard-coded fallback layout: it would hold only for the default fleet and for an empty
   `ownFleet`, and ADR 0002 says that changing the fleet is free for the bot.

### Shooting

Hunt/target with a probability density. It is a standard technique; the page only motivates its
"shoot the middle of the gap".

1. **State.** The shots with their results, the sizes of the sunk ships, and the full fleet
   learned at the first `placeShip` (own fleet plus remaining sizes; both players have the same
   fleet). `ShotKnowledge` records `shot.position` from `onShotResult`, never a remembered
   answer; `onShotResult` never throws, also on `SUNK` with a null `sunkShip`.
2. **Density.** For every ship still unsunk, **counted by how many of each size remain** (four
   ships of size 2 weigh four times one), and for every placement that fits the board, add one
   to each of its cells. A placement is dropped if it covers a known miss, a cell of a sunk ship,
   or an edge neighbour of a sunk ship (spec 5), or if one of its cells is edge-adjacent to an
   unsunk hit that the placement does not cover (that hit would belong to another ship that
   touches this one by an edge, which spec 3.2 forbids). A diagonal cell is never excluded.
3. **Hunt** (no unsunk hit): shoot the cell of the highest density. Randomness only breaks ties
   between cells of equal density.
4. **Target** (an unsunk hit exists): count only the placements that cover at least one unsunk
   hit. Two hits fix the axis and the drop rule finishes the ship without a state machine. After
   `SUNK` the sunk cells and their edge neighbours leave the density; other hits stay unsunk. If
   no placement covers an unsunk hit (an inconsistent state), or none of the placements that do has an
   available cell, use the hunt density. The target density is `DensityMap.targetCountMap`.
5. **Retry.** A `chooseShot` call is a retry when the last answer is still in
   `availablePositions` (spec 7: `availablePositions` overrides what the bot remembers; this
   agrees with "no `onShotResult` in between" under our engine and survives a lost
   `onShotResult`). Every answer rejected in the current turn is excluded, and the answer is a
   random remaining available cell: the simplest path, because the density may fail the same way
   again.
6. **Never throws.** `chooseShot` returns a member of `availablePositions`; if the density has
   nothing, a random member. `Random` is a constructor parameter with a default (spec 7).
   The density is built without mutating a map (`groupingBy { }.eachCount()` over the covered
   cells).

### Structure and delivery

All in `jd.mg.ships.bot`, depending only on `tournament.api` and the stdlib: `TournamentBot` (the
`Bot`, one constructor `TournamentBot(random: Random = Random.Default)`, so a public no-argument
constructor exists and none exists only for tests), `BotBoard` (width and height as constructor
parameters that default to the constants of ADR 0002; `TournamentBot` always uses the defaults, the
planner and the shooter take a board so tests can use a 6 x 4 one; **one** neighbour
function, used by the planner and the density, so a rule change is one edit), `PlacementPlanner`,
`ShotKnowledge`, `DensityMap` and `ShotChooser` (hunt, target and the retry rule of shooting). The class
name `jd.mg.ships.bot.TournamentBot` is the owner's choice.

- **Placement and wiring:** the agreement test of the `BotBoard` constants against `RulesConfig.DEFAULT`, the plan with
  **uniform** draws, the deterministic re-plan, the retry rule, `chooseShot` returning a random
  available cell. `TournamentBot` is then playable, and `MatchRunner` switches player 1 to it.
  `chooseShot` before the first `placeShip` returns a random available cell. The `ShotChooser` is
  built lazily at the first shot call, from the fleet learned at the first `placeShip`.
- **Shooting:** the density with hunt, then target, as two PRs. The first (hunt) holds `BotBoard`,
  `ShotKnowledge`, `DensityMap`, `ShotChooser` and the **import-scan test** of ADR 0003 for `bot/**`
  and `rules/**`, so the isolation is enforced from the first bot file on. A `SUNK` result whose ship
  is missing, off the board, without the shot cell or already known counts as a hit only.
- **Measurement:** the harness, then the measurement of the weights; no weight was
  kept, the placement stays uniform.

## Measuring the soft weights

`RandomBot` ignores results, so the number of shots it needs does not depend on where the ships
are: the placement weights have **no effect** against it, and a density bot wins nearly every
game against it whatever its weights. Neither shows anything. Instead:

- the metric is the mean number of shots our own **density shooter** needs to sink the whole
  fleet, on paired seeds (weighted placement and uniform placement on the same seeds, the same
  shooter seed on both sides). **Higher is better**: the fleet hides better;
- at least 1000 paired seeds, fixed before measuring; a weight stays only if it **raises** the mean
  by more than two standard errors (mean difference > 2 SE of the paired differences), otherwise
  it is set to neutral. The harness is test code (`./gradlew simulation`, `-Pseeds=N`);
- avoiding the first and last column probably **hurts** against a density shooter: edge cells
  have the lowest density, so avoiding them puts ships into the cells it checks first. Tip 1 is
  therefore the first one expected to fail the test.
  The first measurement (1000 paired seeds, harness calibration) agrees: ships hugging the border
  need 4.85 shots more than uniform ones (z 26), ships hugging the centre 2.4 fewer (z -13.8), and
  uniform against uniform on other seeds shows no difference (z 0.2). Tip 1 therefore stays out
  unless the weights PR measures otherwise.

### Result of the weights measurement

1000 paired seeds (0 until 1000), each tip as a weight of factor 3 (or 1/3 for the opposite) in a
largest-first draw, against the same draw with no weights (`WeightedPlacementSource` in the
harness). Mean shots of our density shooter, A minus B (higher = A hides better):

| A against neutral | A - B | SE | z | verdict |
|---|---|---|---|---|
| vertical (tip 4) | -0.01 | 0.18 | -0.1 | below the bar |
| horizontal (the opposite) | +0.14 | 0.17 | 0.8 | below the bar |
| avoid columns 1, 5, 10 (tip 1) | -1.16 | 0.17 | -6.8 | **hurts** |
| prefer columns 1, 5, 10 (the opposite) | +3.48 | 0.18 | 19.2 | helps |
| grouped (tip 5) | +0.28 | 0.17 | 1.6 | below the 2 SE bar |
| spread (the opposite) | +0.13 | 0.17 | 0.8 | below the bar |
| all three tips together | -0.99 | 0.17 | -5.9 | **hurts** (tip 1) |
| planner against neutral (null row) | +0.02 | 0.18 | 0.1 | below the bar, as it must |

The neutral mean is 50.95 shots. By the rule above, **no tip of the page stays**: tips 4 and 5 do
not reach 2 SE (a difference too small to see at 1000 seeds is not proof of none; for tip 4 none is
expected, since the density is symmetric in x and y), and tip 1 hurts, as expected. The first,
middle and last column together hide a fleet better against a density shooter (+3.48 shots, about
7 % of 50.95); this is the page's tip turned upside down, and it was measured against this one
shooter only. The measurement does not say which of the three columns causes it.

### Check against a second shooter (parity hunt)

The result above was measured against our own density shooter only, and the owner kept the placement
uniform partly out of caution about the +3.48 of the first, middle and last column. To check it, the same
harness ran with a second, hand-written shooter (`ParityHuntBot`, test code): random placement, a hunt on
one colour of a checkerboard (`(x + y)` even), and after a hit it finishes the ship along its axis. It
does not use the sizes of the ships that are left. Same method as above: 1000 paired seeds (0 until 1000),
the same weights, A minus B in shots of the parity shooter (higher = A hides better); the mean of the
neutral placement is 70.82 shots (the density shooter needs 50.95).

| A against neutral | A - B | SE | z | verdict |
|---|---|---|---|---|
| vertical | -0.12 | 0.22 | -0.6 | no difference |
| horizontal | -0.07 | 0.23 | -0.3 | no difference |
| avoid columns 1, 5, 10 | +0.21 | 0.22 | 0.9 | no difference |
| prefer columns 1, 5, 10 | -0.65 | 0.22 | -2.9 | **hurts** |
| grouped | -0.13 | 0.22 | -0.6 | no difference |
| spread | -0.11 | 0.22 | -0.5 | no difference |
| all three tips together | +0.42 | 0.22 | 1.9 | below the 2 SE bar |
| planner against neutral (null row) | +0.03 | 0.22 | 0.1 | no difference, as it must |
| edge hugging (calibration) | -1.03 | 0.22 | -4.8 | hurts |
| centre hugging (calibration) | +0.48 | 0.22 | 2.3 | helps, weakly |

- **The +3.48 does not carry over.** Against the parity shooter, preferring the three columns *hides worse*
  by 0.65 shots (z -2.9), against +3.48 for the density shooter. The gain belongs to the density shooter,
  not to the placement: a different shooter reverses the sign. This is the evidence for the decision that
  was made on caution: **placement stays uniform**, with no weight to chase.
- The calibration rows flip too: edge hugging was +4.85 against the density shooter and is -1.03 here. No
  placement bias helps against both shooters, so none can be called safe; uniform has no bias to exploit.
- Ten rows are judged at 2 SE each, so a false verdict is expected in about every second table; the weak
  centre-hugging row (z 2.3) is of that size and is not read as a result. Why the density shooter and the
  parity shooter react in opposite ways was not investigated.
- No tip passes the rule of the section above against this shooter either (none hides better by more than 2 SE
  among the tips of the page), so the outcome of the first measurement stands.

Run it with `./gradlew simulation --tests '*OptInSimulationTest.soft placement weights against neutral weights, measured with the parity hunt shooter*'`.

### Why the placement stays uniform

The sign flips with the shooter. Ships at the border are harder to find for the density shooter, because
it has the lowest density there (the mechanism expected in the section above), but easier to find for the
parity shooter (for this one only the sign was measured, the reason was not investigated). We do not know
which shooter the tournament rival uses, so no deviation from the uniform distribution is safe. Uniform
is the safest choice, because it has no bias that an opponent could exploit.

### Check against a stronger opponent through the engine

Until now the only opponent in a played match was `RandomBot`, which ignores every result and so says
little about a tournament. The same engine match (`./gradlew simulation`, 1000 games, seeds 0 until 1000,
the real `Game` with guards and the 10 s move limit) was played against `ParityHuntBot`. The opponent
column is the mean number of shots that opponent needs on the fleets the bot hid.

| Opponent | Bot won | Forfeits | Invalid moves | Bot, mean shots | Opponent, mean shots on the same fleets |
|---|---|---|---|---|---|
| `RandomBot` | 1000 of 1000 | 0 | 0 | 51.04 | 97.65 |
| `ParityHuntBot` | 999 of 1000 | 0 | 0 | 51.03 | 70.85 |

- The bot needs about 20 shots fewer than the parity opponent on the same fleets (a gap of about 28 %),
  and still wins 99.9 % of the games. The first shooter is drawn at random in each game, so this is not a
  head start.
- The parity opponent is clearly stronger than `RandomBot` (70.85 against 97.65 shots) and clearly weaker
  than the tournament bot. It is a stronger reference, not the strongest possible one: a density shooter of
  our own kind would be a mirror, and the real opponents are unknown. The result says that the bot beats
  the usual hand-written baseline by a wide margin, not that it wins any tournament.
- The opponent places its ships at random, so this match does not test our placement against a smart
  shooter; the section above does.
- No forfeit and no invalid move in 2000 games, against both opponents.

### Two tournament bots against each other

A mirror match through the engine (`./gradlew simulation`, 1000 games, seeds 0 until 1000): `TournamentBot`
is both player 1 and player 2, and the first shooter is drawn at random in each game. It checks the
engine and the bot under a symmetric load and shows whether a seat has an edge.

| Games | Player 1 won | Forfeits | Invalid moves (player 1) | Player 1, mean shots | Player 2 needs on the fleets of player 1 |
|---|---|---|---|---|---|
| 1000 | 521 (52.10 %) | 0 | 0 | 48.43 | 50.97 |

- Player 1 won 52.1 % of the games. For two equal bots and a random first shooter the expectation is 50 %,
  with a standard error of 1.6 points at 1000 games, so z is about 1.3: **no seat has a measurable edge**.
- The 48.43 mean shots of player 1 is not comparable with the 50.97: a game ends when a fleet is sunk, so
  player 1's count is cut short in every game it loses. The 50.97 is measured on the fleets player 1 hid with
  the density shooter, to the end, and agrees with the 50.95 of the neutral placement in the weights measurement: the opponent
  is the same bot, not a weaker or a stronger one.
- No forfeit in 1000 games for either side. The invalid-move counter covers player 1 only (it is the
  `CheckedBot` around our bot); an invalid move of player 2 that does not end the game is not counted.
- A mirror match says nothing about the strength of the bot, only that the engine and the bot are
  consistent. The strength is in the two tables above.

## Rejected alternatives

- **Take the page literally** (shoot the columns 1, 5, 10 and "easy" cells first, expect
  horizontal ships), as a hunt prior or tie-break: it is a model of human habit with no coverage
  guarantee; against `RandomBot` its result is already known (no effect), and against a density
  opponent it has no reason to help. It would be code built to be deleted.
- **Parity (checkerboard) hunt plus a target state machine:** the usual baseline, but it needs
  hand-written states for the axis and the finishing and does not use the remaining sizes. The
  density covers both and is shorter to test; it tends towards a checkerboard without
  guaranteeing one.
- **Uniform random placement only:** valid, but ignores what the owner took from the page. It is
  the starting point of the placement and the reference of the measurement.
- **Hard placement rules from the page** (never use columns 1, 5, 10; at most two horizontal
  ships): can make a dense fleet unplaceable. They are weights.
- **A hard-coded fallback layout:** see Placement 3.

## Consequences

- The placement weights have **no proven effect** against a bot opponent. The measurement applied the
  rule above: none stays, and the owner chose to keep the placement uniform, also against the one
  measured gain (preferring the first, middle and last column, +3.48 shots against our own
  density shooter).
- Each call recounts the density: a few distinct sizes x 2 directions x 100 cells x at most 5
  cells, far below 50 ms; tests check the maximum over many seeds on a warm JVM. The simulation
  itself measures no call time; nothing runs on a cold JVM.
- Spec 3.3 is amended in the same PR: it no longer names a fixed fallback layout.
- The adjacency rule exists in the bot and in the engine (ADR 0002). The tests of the bot's
  placements use the engine's `PlacementValidation` and `FleetPlacement` (tests may import
  them), so the duplicate is checked against the engine itself.
- Tests come first (TDD) from spec 3, 5 and 7:
  - a seeded property test: build a random valid enemy fleet, shoot it in a random order, and
    after every shot assert that the true placement of no unsunk ship was dropped (the strongest
    proof that the deductions are sound; it assumes a rule-abiding opponent and truthful results);
  - the worked cases: two diagonal hits of different ships keep both true ships; a hit diagonal
    to a sunk ship drops the placements through the neighbour cells of that ship and keeps the
    others;
  - the table of spec 5, including "a diagonal is not excluded"; a non-square board (spec 9.10);
  - the retry rules, membership of `availablePositions`, and the 50 ms bound.
