# Battleships recruitment task

Kotlin implementation of the battleships game and a tournament bot (recruitment task).
Task text: [docs/TASK.md](docs/TASK.md). Further docs (architecture, decisions): `docs/`.

## Hard constraints

- Do not change the package, names or signatures in `Bot.kt` (the tournament contract).
- The bot class needs a public no-arg constructor; the bot must be copyable into the
  tournament engine without extra libraries.

## Development approach: TDD

- Tests come before the code: we write the tests first, then the application logic.
  The rule binds all project agents in `.claude/agents/`; the cycle is: API skeleton with `TODO()` → red tests → logic → refactor.
- Red → green → refactor: a failing test first, the simplest logic that makes it pass, then
  refactoring with the tests green.
- A test follows from the specification ([docs/specs/game-rules.md](docs/specs/game-rules.md)),
  not from the implementation.
- In a pull request, the commit with the tests comes before the commit with the logic.
- An API skeleton (signatures needed to compile the tests) may be written before the logic;
  it contains no logic.
- A bugfix starts with a test that reproduces the bug.

## Code conventions

- A function that returns a `List` has a name ending in `List` (`shipCellList`, `edgeNeighbourList`),
  so the return type is visible at the call site.
- Rule parameters (such as `RulesConfig`) are held by the class that applies the rules, not passed
  to every function.

## Working in the repository

- `main` is protected: everything goes in through pull requests, squash-merged,
  with the required `check` passing.
- Naming of branches, commits and PR titles: use the `git-naming` skill
  ([.claude/skills/git-naming/SKILL.md](.claude/skills/git-naming/SKILL.md)).
- Project subagents live in `.claude/agents/`.
