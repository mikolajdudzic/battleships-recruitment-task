# Code style

Rules for Kotlin code in this repository. Formatting that a tool can check is enforced by
ktlint (`.editorconfig`) and detekt (`detekt.yml`) in `./gradlew check`. The rest is a review
convention.

## Naming

- A function that returns a `List` has a name ending in `List` (`shipCellList`, `edgeNeighbourList`),
  so the return type is visible at the call site.
- A `Map` has a name ending in `Map` (`fleetMap`, `shotCountMap`), for the same reason.
- A local `val` whose type is not obvious from the right-hand side is written with its type
  (`val fleet: FleetPlacement = fleetMap.getValue(id)`), so a reader sees it without the IDE.

## Design

- Rule parameters (such as `RulesConfig`) are held by the class that applies the rules, not passed
  to every function.
- Do not mutate a collection to build a result inside a function. Prefer a new value (`fold`,
  `minus`, `map`) over `toMutableList()` and `remove`. This does not cover a field that holds state
  accumulated across separate calls (`FleetPlacement.acceptedShips`, `TargetBoard.shotSet`,
  `GameLogRecorder.lines`, `Game.shotCountMap`, the bot's `rejectedSet` fields): declare it `val`
  with a mutable collection type and mutate it in place (`add`, `addAll`, `clear`, index assignment)
  instead of reassigning a new immutable value on every call.
- Keep the syntax easy to read: no generic functions or classes of our own (`<T : Any>`) and no
  function-typed parameters (`ask: () -> Answer`) in game code. Prefer a few concrete types and a
  short loop, even when it repeats a few lines. Where a callback is needed, use a `fun interface`
  (`GameListener`, ADR 0004).
- Do not nest collection or scope functions (`any`, `map`, `flatMap`, `let`) inside each other.
  Name the intermediate result in a `val`, or move the inner step to a small function.

## Blank lines

- In production code a group of local `val` declarations is separated from the statement that
  follows it (`require`, `if`, `return`) by one blank line. In a block with `require` calls, keep
  the `require` calls together and put the `val` between two blank lines.
- Consecutive declarations (`val` after `val`) have no blank lines between them.
- Tests keep the compact arrange, act, assert layout and are not bound by the two rules above.
- A blank line before a declaration that follows other statements is a ktlint rule
  (`ktlint_standard_blank-line-before-declaration`).

## Formatting

- A multi-line `&&` or `||` chain keeps the continuation indent that ktlint (`standard:indent`)
  requires. Flush-left chains are not possible without turning the whole indent check off.

## Not enforced by a tool

- Naming of list-returning functions and `Map` names, explicit types of non-obvious locals, the rule
  against mutating collections, the nesting rule (it applies to tests too), the ban on our own generics
  and function-typed parameters, and the blank lines around `val` are review conventions.
