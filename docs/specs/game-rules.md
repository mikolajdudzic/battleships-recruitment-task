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
architectural).

## 1. Board

- Square board, 10 × 10 cells. Each player has one board; a player shoots at the
  opponent's board.
- `Position(x, y)`: `x` is the column, `y` is the row. `(0,0)` is the top-left cell,
  `(9,9)` the bottom-right one. Valid coordinates are `0..9`.
- Board size and fleet live in **one rules configuration object**. No magic numbers
  elsewhere: the technical interview includes a live change of the rules.

## 2. Fleet

| Ship size | Count |
|---|---|
| 5 | 1 |
| 4 | 2 |
| 3 | 3 |
| 2 | 4 |

- 10 ships, 30 of 100 cells (a dense board). Both players have the same fleet.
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
2. every cell lies on the board (`0..9` in both coordinates),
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

Bounds examples: size 5 horizontal at `(5,0)` fits (`x` = 5..9), at `(6,0)` does not.
Size 4 vertical at `(0,6)` fits (`y` = 6..9), at `(0,7)` does not. Negative coordinates are
off the board.

### 3.3 Placement protocol

- Both fleets are placed completely **before the first shot**.
- `placeShip(ownFleet, remainingShipSizes)` is called **once per ship**, so ten times per game
  when every answer is valid. It returns **one** next ship.
- `ownFleet` – ships of this bot accepted so far, in acceptance order. `remainingShipSizes` –
  sizes still to be placed, with duplicates (e.g. `[5,4,4,3,3,3,2,2,2,2]` at the start).
- The bot chooses which of the remaining sizes to place next. **[Interpretation]** The order
  of `remainingShipSizes` is not specified; the bot must not rely on it.
- A valid answer is added to `ownFleet` and one occurrence of its size is removed from
  `remainingShipSizes`. An invalid answer changes nothing and the same player is asked again
  (see 6).
- Because the board is dense and early ships constrain later ones, a bot that places greedily
  can dead-end: no valid placement is left for a remaining size. The bot must plan the whole
  fleet (randomized with backtracking) rather than place greedily.

## 4. Game flow

1. Placement (3.3) for both players.
2. **The first shooter is chosen randomly** (injected `Random`).
3. Players alternate. On their turn a player shoots one cell of the opponent's board.
4. **After every valid shot – miss, hit or sunk – the turn passes to the other player.**
   There is no extra shot after a hit or a sink.
5. The game ends **immediately** when a player sinks the opponent's last ship; that player
   wins. **[Interpretation]** There is no compensating shot for the other player. The sample
   log agrees: player 1 shot first, both have 48 shots, player 2 shot last and won.
6. A game can also end by a forfeit (see 6).

In the local game **player 1 is our bot** and **player 2 is the baseline opponent**. Who shoots
first is independent of the numbering: when player 2 shoots first, the log starts with an
`enemy-shot` line.

### 4.1 Shots

- A shot is valid if its cell is on the board and has **not been shot before by the same
  player** at that opponent board. Any such cell is allowed, **including cells that can be
  deduced to be empty** (next to a sunk ship, etc.).
- `chooseShot(availablePositions)` receives exactly the cells the bot has not shot yet
  (all 100 on the first shot). **[Interpretation]** Their order is unspecified. The returned
  position must be one of them. Anything else is an invalid move.
- Result of a valid shot:
  - `MISS` – the cell holds no ship.
  - `HIT` – the cell holds a ship that still has unhit cells afterwards.
  - `SUNK` – the shot hit the last unhit cell of a ship.

### 4.2 What each side learns

- The shooter learns the result of its own shot. Only on `SUNK` does it learn the **exact
  placement** (size, first cell, direction) of the ship: `Shot.sunkShip` is non-null if and
  only if `result == SUNK`, and it contains the shot position.
- A `HIT` does not say which ship was hit or how long it is.
- **The bot never sees the opponent's shots.** `onShotResult` reports only the bot's own valid
  shots. There is no callback for the opponent's move or for the end of the game.
- A new bot instance is created **for every game**. No learning between games, no static
  mutable state in the bot.

## 5. Valid and invalid deductions

Because ships never share an edge, the following hold. Strategy code may rely on exactly
these, no more.

| Fact | Valid? |
|---|---|
| The **edge-adjacent** cells of a sunk ship contain no ship. | ✅ |
| The **diagonal** cells of a sunk ship may well contain a ship. | ⚠️ not known empty |
| Two orthogonally adjacent hit cells belong to the **same** ship. | ✅ |
| Cells covered by a sunk ship's placement are accounted for; remaining unsunk hits belong to unsunk ships. | ✅ |
| After a sink, "all neighbours including diagonals are empty" (classic rules). | ❌ wrong here |

Example: a sunk size 2 ship at `(3,3)` H (cells `(3,3),(4,3)`) makes `(2,3)`, `(5,3)`, `(3,2)`,
`(4,2)`, `(3,4)`, `(4,4)` known empty. The cells `(2,2)`, `(5,2)`, `(2,4)`, `(5,4)` are **not**
known empty.

The bot may avoid shooting known-empty cells, but the engine accepts such shots.

## 6. Invalid moves, timeouts, forfeits

A *move* is one answer to `placeShip` or `chooseShot`.

- **Invalid move:** a placement that violates 3.2, a position outside `availablePositions`,
  or a call that throws. **[Interpretation]** An exception counts as an invalid move.
  The same player is asked again, with the same arguments.
- **Three consecutive invalid moves = loss.** **[Interpretation]** The counter is per player,
  spans placement and shooting, and is reset by any valid move.
- **More than 500 ms for one move = loss** immediately, with no retry. The limit is on
  wall-clock time of a single `placeShip` or `chooseShot` call. **[Interpretation]** A call
  that never returns also counts: the engine must not hang.
- `onShotResult` is not a move. **[Interpretation]** It has no time limit of its own, but an
  exception from it must not crash the game: the engine catches it and goes on.
- The engine never trusts the bot: every move is validated, every exception caught.
- A forfeit ends the game at once; the forfeiting player loses. Only valid shots count in
  `total-shots` / `enemy-total-shots`.

## 7. Bot constraints derived from the contract

- `Bot.kt` is frozen: package `jd.mg.ships.tournament.api`, all names and signatures.
- The bot class has a public no-argument constructor.
- The bot depends only on `jd.mg.ships.tournament.api` and the Kotlin stdlib, so its source
  files can be copied into the organiser's engine.
- It receives neither the board size nor the fleet. It derives them (fleet from
  `remainingShipSizes` at the first `placeShip`, board from the bounds of `availablePositions`
  at the first `chooseShot`) or takes them from a constant inside the bot package. Either way,
  one place only.
- It must never throw and must always return a position from `availablePositions`; if its
  logic fails, it falls back to any available position.
- It does no I/O and starts no threads. Each move stays well below 500 ms.

## 8. Log format

One run plays **one game** and writes `ships-game-yyyyMMdd-HHmmss.log` from **player 1's
perspective**. In the sample, the file-name timestamp equals the time of the first line.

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
pos        = "(" x "," y ")"                              (no spaces)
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
  placement order (the sample lists them in descending size).
- Only valid actions are logged. **[Interpretation]** Invalid moves and forfeit reasons have
  no line type in the sample, so none is invented. Diagnostics go to stdout/stderr. A new
  line type needs a change of this file first.
- Time stamps come from the injected `Clock`. They must not decrease. Nothing else is
  required of them.

## 9. Checklist of mistakes agents tend to make

1. **Corner touch is legal.** Only a shared edge or an overlap is rejected. After a sink only
   edge-adjacent cells are empty, not diagonal ones.
2. **No extra shot after a hit.** The turn always passes after a valid shot.
3. **A dense board:** random placement needs retries or backtracking, and a greedy fleet can
   dead-end.
4. `placeShip` places **one ship per call**, and `remainingShipSizes` has duplicates.
5. The bot never sees the opponent's shots. `onShotResult` is only for its own shots.
6. A new bot instance per game; no state shared between games.
7. The returned shot must come from `availablePositions`. A known-empty cell is still legal.
8. The game ends at the last sink, with no compensating shot for the other player.
9. `Shot.sunkShip` is set only on `SUNK`; `ship-size` appears in the log only for `sunk`.
10. `(x, y)` is column, row. Do not swap them in indexing (`grid[y][x]`).

## 10. Sample log facts (verified by replaying it)

Use these as test vectors. The sample will be copied to `src/test/resources/`.

- Player 1's fleet and player 2's fleet both match the fleet in section 2 and fit the board.
- Neither fleet has a shared edge or an overlap. Player 1's fleet has three diagonal
  cell pairs of different ships, player 2's none.
- Player 1 shot first. Shots strictly alternate: 48 and 48.
- Replaying every shot against the revealed fleets reproduces every `miss` / `hit` /
  `sunk ship-size=n`.
- The last event is player 2's `sunk`, followed by `game-over: result=loss`.
