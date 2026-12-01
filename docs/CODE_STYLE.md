# Code style

Rules for Kotlin code in this repository. Formatting that a tool can check is enforced by
ktlint (`.editorconfig`) and detekt (`detekt.yml`) in `./gradlew check`. The rest is a review
convention.

## Naming

- A function that returns a `List` has a name ending in `List` (`shipCellList`, `edgeNeighbourList`),
  so the return type is visible at the call site.

## Design

- Rule parameters (such as `RulesConfig`) are held by the class that applies the rules, not passed
  to every function.
- Do not mutate a collection to build a result. Prefer a new value (`fold`, `minus`, `map`)
  over `toMutableList()` and `remove`.
- Do not nest collection or scope functions (`any`, `map`, `flatMap`, `let`) inside each other.
  Name the intermediate result in a `val`, or move the inner step to a small function.

## Blank lines

- In a block with `require` calls, keep the `require` calls together and separate a `val` from them
  with one blank line above and below it.
- Consecutive declarations (`val` after `val`) have no blank lines between them.
- A blank line before a declaration that follows other statements is a ktlint rule
  (`ktlint_standard_blank-line-before-declaration`).

## Not enforced by a tool

- Naming of list-returning functions and the nesting rule are review conventions.
  ktlint `indent` forces the continuation indent in a multi-line `&&` chain, so that style
  is not configurable without turning the whole indent check off.
