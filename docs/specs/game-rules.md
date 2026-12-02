# Game rules specification

The single source of truth for the rules of the game, the bot contract and the log format.
Agents implement, test and review against this file.

**Sources, in order of authority:**

1. [TASK.md](../TASK.md) – the organiser's task text (Polish).
2. [Bot.kt](../../src/main/kotlin/jd/mg/ships/tournament/api/Bot.kt) – the frozen contract.
3. [Sample log](../ships-game-20261119-195948.log) – the organiser's example of a game log.
4. This file – restates the above and settles what they leave open.

Everything marked **[Interpretation]** is our reading of a point the sources leave open.
It is binding for this repository until changed here. Do not silently decide such a point
in code: change this file in a separate PR (and write an ADR if the decision is
architectural). Statements not marked are taken from the sources.

## 1. Board and rules configuration

- A rectangular board of `boardWidth` × `boardHeight` cells, by default 10 × 10 (the
  TASK.md board). **[Interpretation]** The board need not be square; nothing in the rules
  may assume `boardWidth == boardHeight`. **[Interpretation]** Rectangular boards are only a matter of configuration: changing `boardWidth` or `boardHeight` is all that is needed and no other rule changes. The MVP plays on the default 10 × 10 board, so a non-square board is not required for the MVP. It stays configurable only to keep a rules change cheap and so that tests on a non-square board (e.g. 6 × 4) catch swapped `x` and `y`. Each player has one board; a player shoots at the
  opponent's board.
- `Position(x, y)`: `x` is the column, `y` is the row. `(0,0)` is the top-left cell,
  `(boardWidth - 1, boardHeight - 1)` the bottom-right one (`(9,9)` by default). A position
  is on the board if and only if `x in 0 until boardWidth` and `y in 0 until boardHeight`.
- All rule parameters live in **one rules configuration object**: board width and height,
  fleet, the per-move time limit (500 ms) and the number of consecutive invalid moves that
  loses (3). No magic numbers elsewhere. The configuration validates itself: `boardWidth`
  and `boardHeight` at least 1, non-empty fleet, every size at least 1 and at most
  `max(boardWidth, boardHeight)`.
- TASK.md says the technical interview includes a live change in the code.
  **[Interpretation]** It may well be a change of a rule (board width or height, fleet, a
  limit), so each rule, such as "corner touch is allowed" or "the turn passes after every
  valid shot", lives in exactly one function. The one exception is the retry rule for invalid
  moves and timeouts (section 6): it is a short loop, written once for placement and once for
  shooting, and the limit comes from the configuration, so changing it is still one
  configuration change.

## 2. Fleet

| Ship size | Count |
|---|---|
| 5 | 1 |
| 4 | 2 |
| 3 | 3 |
| 2 | 4 |

- 10 ships, 30 of 100 cells on the default 10 × 10 board (a dense board). Both players have
  the same fleet.
- A ship is a straight line of `size` cells. It never changes after placement.

## 3. Ship placement

Before the first shot each player decides the position of the whole fleet, and it never
changes afterwards. This section defines how a ship occupies cells (3.1), when a placement
is valid (3.2) and how the bot and the engine exchange placements (3.3).

### 3.1 Geometry

`ShipPlacement(size, position, direction)`. `position` is the **first cell**.

- `HORIZONTAL`: cells `(x + i, y)` for `i` in `0 until size` (extends to the right).
- `VERTICAL`: cells `(x, y + i)` for `i` in `0 until size` (extends downwards).

### 3.2 A placement is valid if and only if

1. its `size` is one of the sizes still to be placed (see 3.3),
2. every cell lies on the board (`x in 0 until boardWidth`, `y in 0 until boardHeight`),
3. no cell is shared with an already accepted ship (**overlap**),
4. no cell is **edge-adjacent** to a cell of an already accepted ship.

Edge-adjacent means orthogonal neighbours: Manhattan distance 1, i.e. `(x±1, y)` or
`(x, y±1)`. A shared edge is forbidden, whether the ships touch side by side or end to end.

**Ships may touch by corners.** Diagonal neighbours (`(x±1, y±1)`) of different ships are
allowed. The classic "no touching at all" rule does **not** apply. Evidence: in the sample
log player 1's ships `size=4 pos=(0,6) dir=horizontal` and `size=4 pos=(4,5) dir=horizontal`
meet at the corner of cells `(3,6)` and `(4,5)`.

Examples (size 2 ships):

| Ship A | Ship B | Verdict |
|---|---|---|
| `(0,0)` H → `(0,0),(1,0)` | `(2,1)` H → `(2,1),(3,1)` | valid, corner touch `(1,0)`–`(2,1)` |
| `(0,0)` H → `(0,0),(1,0)` | `(2,0)` H → `(2,0),(3,0)` | invalid, shared edge `(1,0)`–`(2,0)` (end to end) |
| `(0,0)` H → `(0,0),(1,0)` | `(0,1)` H → `(0,1),(1,1)` | invalid, shared edge (side by side) |
| `(0,0)` H → `(0,0),(1,0)` | `(1,0)` V → `(1,0),(1,1)` | invalid, overlap at `(1,0)` |

Bounds rule: a `HORIZONTAL` ship fits if and only if `x >= 0`, `x + size <= boardWidth` and
`y in 0 until boardHeight`; a `VERTICAL` ship fits if and only if `y >= 0`,
`y + size <= boardHeight` and `x in 0 until boardWidth`.

Bounds examples on the default 10 × 10 board: size 5 horizontal at `(5,0)` fits
(`x` = 5..9), at `(6,0)` does not. Size 4 vertical at `(0,6)` fits (`y` = 6..9), at `(0,7)`
does not. Negative coordinates are off the board.

Bounds examples on a non-square 6 × 4 board (`boardWidth` = 6, `boardHeight` = 4): size 5
horizontal at `(1,0)` fits (`x` = 1..5), at `(2,0)` does not; size 5 vertical at `(0,0)`
does not fit (`y` would reach 4). Size 4 vertical at `(5,0)` fits (`y` = 0..3), at `(0,1)`
does not. `(5,3)` is the bottom-right cell; `(3,5)` is off the board.

### 3.3 Placement protocol

- Both fleets are placed completely **before the first shot**. **[Interpretation]** Player 1
  places its whole fleet, then player 2; the first shooter is drawn after both fleets are
  complete. The order between players does not matter to a bot (no information flows
  between them); it only has to be fixed in our engine.
- `placeShip(ownFleet, remainingShipSizes)` is called **once per ship**, so ten times per game
  when every answer is valid. It returns **one** next ship.
- `ownFleet` – ships of this bot accepted so far. `remainingShipSizes` – sizes still to be
  placed, with duplicates (e.g. `[5,4,4,3,3,3,2,2,2,2]` at the start). **[Interpretation]**
  The order of both lists is not specified. A bot treats `ownFleet` as a set and does not
  rely on the order of `remainingShipSizes`; our engine passes both in a fixed order
  (`ownFleet` in acceptance order, `remainingShipSizes` in the order of the fleet in the
  configuration, which is descending for the default fleet).
- The bot chooses which of the remaining sizes to place next.
- A valid answer is added to `ownFleet` and one occurrence of its size is removed from
  `remainingShipSizes`; the order of the remaining sizes is kept. An invalid answer changes
  nothing and the same player is asked again (see section 6).
- **Invariant for the bot:** because the board is dense, a bot that places greedily can
  dead-end (no valid placement is left for a remaining size). Before returning a ship, the
  bot must hold a complete valid fleet that contains every ship accepted so far, as long as
  `ownFleet` follows the bot's own plan or a completion exists. It gets
  there by a bounded search; when that search fails or has to start again from a given
  `ownFleet`, by a deterministic search from `ownFleet`. A fixed layout is not enough: it
  holds only for one fleet and an empty `ownFleet`. The method (randomised backtracking, then
  the deterministic search; ADR 0006) is a design decision.

## 4. Game flow

1. Placement (3.3) for both players.
2. **The first shooter is chosen randomly** (injected `Random`).
3. Players alternate. On their turn a player shoots one cell of the opponent's board.
4. **After every valid shot – miss, hit or sunk – the turn passes to the other player.**
   There is no extra shot after a hit or a sink.
5. The game ends **immediately** when a player sinks the opponent's last ship; that player
   wins. TASK.md says the game ends when the last enemy ship is sunk. **[Interpretation]**
   There is no compensating shot for the other player. The sample log is consistent with
   this but cannot tell the two readings apart: the second shooter won it, and only a first
   shooter's win could have triggered a compensating shot.
6. A game can also end by a forfeit (see section 6).

**[Interpretation]** In the local game **player 1 is our bot** and **player 2 is the baseline
opponent**. Who shoots first is independent of the numbering: when player 2 shoots first,
the first shot line in the log is an `enemy-shot`.

### 4.1 Shots

- A shot is valid if its cell is on the board (section 1) and has **not been shot before by
  the same player** at that opponent board. Any such cell is allowed, **including cells that
  can be deduced to be empty** (next to a sunk ship, etc.).
- `chooseShot(availablePositions)` receives exactly the cells the bot has not shot yet
  (all `boardWidth × boardHeight` cells on the first shot, 100 by default).
  **[Interpretation]** Their order is unspecified. The returned position must be one of
  them. Anything else is an invalid move.
- Result of a valid shot:
  - `MISS` – the cell holds no ship.
  - `HIT` – the cell holds a ship that still has unhit cells afterwards.
  - `SUNK` – the shot hit the last unhit cell of a ship.

### 4.2 What each side learns

- The shooter learns the result of its own shot. On `SUNK` it learns the **exact placement**
  (size, first cell, direction) of the ship: `Shot.sunkShip` is set and contains the shot
  position. **[Interpretation]** Our engine passes `sunkShip = null` for `MISS` and `HIT`;
  a bot must not rely on anything beyond that.
- A `HIT` does not say which ship was hit or how long it is.
- **The bot never sees the opponent's shots.** `onShotResult` reports only the bot's own valid
  shots. There is no callback for the opponent's move or for the end of the game.
  **[Interpretation]** Our engine calls `onShotResult` for every valid shot of the bot,
  including the winning one, and calls no bot method after the game has ended. The winning
  shot's `onShotResult` is the last call; a failure in it is ignored (section 6).
- A new bot instance is created **for every game**. No learning between games.
  **[Interpretation]** The bot also keeps no static mutable state, so several games may
  share one JVM.

## 5. Valid and invalid deductions

Anything that follows from section 3.2 (straight ships, no shared edge, the same fleet for
both players) is a sound deduction. Any other deduction needs a justification from 3.2 and a
test. The table lists the ones that matter.

| Fact | Valid? |
|---|---|
| The **edge-adjacent** cells of a sunk ship contain no ship. | ✅ |
| Two orthogonally adjacent hit cells belong to the **same** ship. | ✅ |
| Each orthogonal neighbour of a hit cell is either part of the same ship or empty. So once two adjacent hits fix the ship's axis, the cells beside the ship across that axis are empty (hits `(6,5)`, `(7,5)` ⇒ `(6,4)`, `(7,4)`, `(6,6)`, `(7,6)` are empty). | ✅ |
| A diagonal neighbour of a hit cell is never part of the same ship (it may be another ship). | ✅ |
| Cells covered by a sunk ship's placement are accounted for; the remaining unsunk hits belong to unsunk ships. | ✅ |
| The enemy fleet is the same as ours, so its remaining sizes are the fleet minus the sizes of sunk ships. | ✅ |
| The **diagonal** cells of a sunk ship contain no ship. | ❌ not known |
| After a sink, "all neighbours including diagonals are empty" (classic rules). | ❌ wrong here |

Example: a sunk size 2 ship at `(3,3)` H (cells `(3,3),(4,3)`) makes `(2,3)`, `(5,3)`, `(3,2)`,
`(4,2)`, `(3,4)`, `(4,4)` known empty. The cells `(2,2)`, `(5,2)`, `(2,4)`, `(5,4)` are **not**
known empty.

The bot may avoid shooting known-empty cells, but the engine accepts such shots.

## 6. Invalid moves, timeouts, forfeits

A *move* is one answer to `placeShip` or `chooseShot`.

- **Invalid move:** a placement that violates 3.2, a position outside `availablePositions`,
  or a call that throws. **[Interpretation]** An exception (any `Throwable`) and a `null`
  returned to the engine count as an invalid move. The same player is asked again with the
  same arguments.
- **Three consecutive invalid moves = loss.** **[Interpretation]** The count is per player;
  the third invalid answer in a row loses; any valid move resets it.
- **More than 500 ms for one move = loss** immediately, with no retry. The limit is on the
  elapsed real time of a single `placeShip` or `chooseShot` call. **[Interpretation]**
  An answer that arrives after the limit is a timeout whatever it contains, and a call that
  never returns counts as a timeout. The engine measures the real elapsed time, never the
  injected log `Clock`.
- `onShotResult` is not a move. **[Interpretation]** The engine still runs it under the same
  500 ms limit, so that it cannot hang the engine: overrunning is a timeout loss, an
  exception is caught and ignored and the game goes on. A bot keeps `onShotResult` to cheap
  bookkeeping. **Exception:** after the winning shot the game is already decided, so a
  timeout or an exception in that `onShotResult` call does not change the result: the
  shooter still wins, `game-over` reports that win and `total-shots` includes the winning
  shot (consistent with section 8.1, point 5). **[Interpretation]** A timeout of
  `onShotResult` after a valid shot that does not win is a forfeit, but the shot is already
  resolved: it is logged (`shot` / `enemy-shot`) and counted in `total-shots` /
  `enemy-total-shots` first, and then the shooter loses.
- The engine never trusts the bot: every move is validated, every exception caught, every
  call guarded. **[Interpretation]** Constructing the bot is not a guarded call: a bot whose
  constructor throws or hangs is not handled by the engine (our own bots are built by the CLI). The program finishes and exits after writing the log, even if an abandoned
  bot call is still running.
- The engine passes the bot fresh read-only copies of its lists, in a deterministic order
  (sizes as in the configuration, positions row by row: `y` in the outer loop, `x` in the
  inner one, i.e. `(0,0), (1,0), …, (boardWidth - 1, 0), (0,1), …`).
- A forfeit ends the game at once; the forfeiting player loses. Only valid shots count in
  `total-shots` / `enemy-total-shots`.

## 7. Bot constraints derived from the contract

- `Bot.kt` is frozen: package `jd.mg.ships.tournament.api`, all names and signatures.
- The bot class has a public no-argument constructor. To inject `Random` in tests, give the
  primary constructor only parameters with defaults (e.g. `random: Random = Random.Default`);
  Kotlin then also generates the no-argument JVM constructor.
- The bot depends only on `jd.mg.ships.tournament.api` and the Kotlin stdlib, so its source
  files can be copied into the organiser's engine. It must not import the engine.
- It learns the fleet from `remainingShipSizes` at its first `placeShip`. It is **not**
  given the board width and height before it has to place ships, so they are constants
  inside the bot package (the engine has its own configuration). A test asserts that the two
  agree for the default rules.
- `ownFleet` and `availablePositions` override whatever the bot remembers. A **retry** is
  detectable: `placeShip` is called with the same `ownFleet` as the last time, or
  `chooseShot` is called again with no `onShotResult` in between. On a retry the bot must
  not repeat its previous answer; it re-plans.
- It never throws. Both methods have a fallback: `chooseShot` returns any available
  position, `placeShip` returns any valid placement of any remaining size.
- It does no I/O and starts no threads. **[Interpretation]** Our target is at most 50 ms
  per call, including the first call on a cold JVM. Tests check the maximum over many seeds.

## 8. Log format

One run plays **one game** and writes `ships-game-yyyyMMdd-HHmmss.log` from **player 1's
perspective**. **[Interpretation]** The file goes to the working directory (the repository
root under `./gradlew run`). The file-name timestamp is the instant of the first log line
(the sample does the same), taken from the same `Clock`.

```text
19:59:48.680 place-ship: size=5 pos=(9,3) dir=vertical
19:59:48.690 shot: pos=(0,2) result=miss
19:59:48.691 enemy-shot: pos=(5,5) result=hit
19:59:48.699 enemy-shot: pos=(7,5) result=sunk ship-size=4
19:59:48.786 game-over: result=loss total-shots=48 enemy-total-shots=48
19:59:48.787 enemy-ship: size=5 pos=(0,5) dir=horizontal
```

Grammar:

```text
line       = time SP event LF
time       = HH ":" mm ":" ss "." SSS                     (24 h clock)
event      = "place-ship: size=" n " pos=" pos " dir=" dir
           | "shot: pos=" pos " result=" res
           | "enemy-shot: pos=" pos " result=" res
           | "game-over: result=" ("win" | "loss") " total-shots=" n " enemy-total-shots=" n
           | "enemy-ship: size=" n " pos=" pos " dir=" dir
pos        = "(" n "," n ")"                              (no spaces)
n          = 1*DIGIT
dir        = "horizontal" | "vertical"
res        = "miss" | "hit" | "sunk ship-size=" n
```

- All keywords are lowercase, fields are separated by single spaces, lines end with `LF`
  (the sample has no `CR` and ends with a final newline).
- `place-ship` – player 1's ships in acceptance order, before any shot.
- `shot` – a valid shot of player 1. `enemy-shot` – a valid shot of player 2 at player 1's
  board. They alternate strictly; the first one belongs to whoever shoots first.
- `sunk ship-size=n` – the shot sank a ship of size `n`. The line does not repeat position
  or direction of the ship.
- `game-over` – result and shot counts from player 1's perspective. `total-shots` counts
  player 1's shots, `enemy-total-shots` player 2's.
- `enemy-ship` – player 2's whole fleet after `game-over`. **[Interpretation]** In player 2's
  placement order (the sample lists them in descending size). A validator compares fleets as
  multisets, in any order.
- Only valid actions are logged. **[Interpretation]** Invalid moves and forfeit reasons have
  no line type in the sample, so none is invented. Diagnostics go to stdout/stderr. A new
  line type needs a change of this file first.
- **[Interpretation]** After a forfeit during placement, `place-ship` and `enemy-ship` list
  only the ships accepted so far (`enemy-ship` may be empty) and there are no shot lines.
- Time stamps come from the injected `Clock`. They must not decrease. Nothing else is
  required of them.
- **[Interpretation]** The log is written once, after `game-over`, from lines stamped at the moment
  of each event by the injected `Clock`; all `game-over` and `enemy-ship` lines carry the time of
  the end of the game. A file of the same name that already exists is an error, never overwritten.

### 8.1 What a log validator checks

The validator is test code (decision D15): it is not part of the delivered program, and the tests use it
to check the log of every simulated game.

1. Line order: `place-ship` lines, then `shot` / `enemy-shot` lines, then exactly one
   `game-over`, then `enemy-ship` lines. Time stamps do not decrease.
2. Each fleet is valid by 3.2, ship by ship. Unless the game was forfeited during
   placement, each fleet equals the configured fleet as a multiset.
3. Shots alternate strictly. Each player's positions are on the board of the configuration
   the validator is given (`x in 0 until boardWidth`, `y in 0 until boardHeight`) and
   unique. Replaying every shot against the other player's fleet reproduces its `miss` /
   `hit` / `sunk ship-size=n`. No shot follows the final sink.
4. `total-shots` is the number of `shot` lines, `enemy-total-shots` the number of
   `enemy-shot` lines.
5. If the replay sinks a whole fleet, the result agrees with it (player 1's fleet sunk:
   `loss`; player 2's: `win`). Otherwise the game ended by a forfeit and either result is
   accepted.

- **[Interpretation]** A text that breaks the grammar of section 8 is reported as one syntax
  problem and nothing else is checked. A defect of the whole text (empty, no final line feed)
  has no line number (the parser reports line 0, the validator no line).
- **[Interpretation]** A line order problem is reported at the first line that cannot follow
  the line before it; a log that does not end with `game-over` or `enemy-ship` lines (no
  `game-over`) is a problem of the whole file. With the line order broken, only the order and
  the time stamps are checked.
- **[Interpretation]** A ship that is invalid by 3.2, including a size that is not still to be
  placed (e.g. a third ship of size 2 in a fleet with two), is an invalid placement and is not
  accepted into its fleet. Fleets are complete when every configured ship is accepted.
- **[Interpretation]** Time stamps are compared as times of day: they carry no date, so a log
  that crosses midnight is reported as a decreasing time stamp at the first line after midnight.
- **[Interpretation]** A log was forfeited during placement when at least one accepted fleet is
  incomplete and there are no shot lines. Then when player 1's fleet is incomplete the result
  is `loss` and an `enemy-ship` line is a fleet mismatch (reported at the first one); when only
  player 2's fleet is incomplete the result is `win`. A log with no `place-ship` line and result
  `loss` is valid. Complete fleets with no shot lines accept either result (a forfeit before
  the first shot).
- **[Interpretation]** Outside a forfeit during placement (also when a fleet is incomplete but
  there are shot lines), the `place-ship` lines and the `enemy-ship` lines are each compared
  with the configured fleet as a multiset of sizes, invalid ships included; a difference is a
  fleet mismatch of the whole file, and the result is judged from the replay.
- **[Interpretation]** The replay shoots at the accepted fleets with the rules of the core.
  The first shot may belong to either player; each later shot belongs to the opponent of the
  shooter before it. The replayed result, not the logged one, drives the game on: a wrong
  logged result is only a wrong shot result, and the winner is judged from the replay. An
  off-board or repeated shot is not replayed, but it still counts as a shot line for point 4.
  An incomplete accepted fleet is not a whole fleet: the logged results of shots at it are not
  compared (the missing ship is already a fleet mismatch), and sinking its accepted ships does
  not end the game.

## 9. Checklist of mistakes agents tend to make

1. **Corner touch is legal.** Between ships only a shared edge or an overlap is rejected
   (a ship must still fit on the board and have a size still to be placed). After a sink only
   edge-adjacent cells are known empty, not diagonal ones.
2. **No extra shot after a hit.** The turn always passes after a valid shot.
3. **A dense board:** random placement needs retries or backtracking, and a greedy fleet can
   dead-end.
4. `placeShip` places **one ship per call**, and `remainingShipSizes` has duplicates (do not
   rely on its order).
5. The bot never sees the opponent's shots. `onShotResult` is only for its own shots.
6. A new bot instance per game; no state shared between games.
7. The returned shot must come from `availablePositions`. A known-empty cell is still legal.
8. The game ends at the last sink, with no compensating shot for the other player.
9. `Shot.sunkShip` is set on `SUNK`; `ship-size` appears in the log only for `sunk`.
10. `(x, y)` is column, row. Row-major indexing is `grid[y][x]`; `grid[x][y]` is the classic
    bug. A swap of `x` and `y` (or of `boardWidth` and `boardHeight`) goes unnoticed on a
    square board, so tests of bounds and cell order need a non-square board (e.g. 6 × 4).
11. The bot has no board width or height before its first `chooseShot`; a placement is
    checked against its own constants.
12. A retried move must differ from the invalid one the bot just gave.

## 10. Sample log facts (verified by replaying it)

Use these as test vectors. The sample will be copied to `src/test/resources/`.

- Player 1's fleet and player 2's fleet both match the fleet in section 2 and fit the board.
- Neither fleet has a shared edge or an overlap. Player 1's fleet has three diagonal
  cell pairs of different ships, player 2's none.
- Player 1 shot first. Shots strictly alternate: 48 and 48.
- Replaying every shot against the revealed fleets reproduces every `miss` / `hit` /
  `sunk ship-size=n`.
- The last shot line is player 2's `sunk`, followed by `game-over: result=loss`.
- No shot in the sample is aimed at a cell next to an already sunk ship, so the legality of
  such shots rests on TASK.md alone.

## 11. Further test vectors the spec requires

- Invalid-move sequences: invalid, invalid, valid continues the game; three invalid in a row
  loses on the third; invalid, valid, invalid, invalid, valid continues.
- A timeout in each of `placeShip`, `chooseShot` and `onShotResult`; an exception in
  `onShotResult` lets the game go on.
- A timeout and, separately, an exception in the `onShotResult` of the winning shot: the log
  still ends with `game-over` reporting the shooter's win.
- A timeout in the `onShotResult` of a valid shot that does not win: the shot line is in the
  log and counted in `total-shots` / `enemy-total-shots`, then `game-over` reports the
  shooter's loss.
- One expected log for a forfeit during placement and one for a forfeit during shooting.
- One complete game on a tiny non-square configuration (for example a 5 × 3 board, i.e.
  `boardWidth` = 5 and `boardHeight` = 3, with fleet `[2]`) with its expected log. It also
  proves that the rules are parametrised.
