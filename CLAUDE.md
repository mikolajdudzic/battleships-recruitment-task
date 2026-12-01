# Battleships recruitment task

Kotlin implementation of the battleships game and a tournament bot (recruitment task).
Task text: [docs/TASK.md](docs/TASK.md). Further docs (architecture, decisions): `docs/`.

## Hard constraints

- Do not change the package, names or signatures in `Bot.kt` (the tournament contract).
- The bot class needs a public no-arg constructor; the bot must be copyable into the
  tournament engine without extra libraries.

## Working in the repository

- `main` is protected: everything goes in through pull requests, squash-merged,
  with the required `check` passing.
- Naming of branches, commits and PR titles: use the `git-naming` skill
  ([.claude/skills/git-naming/SKILL.md](.claude/skills/git-naming/SKILL.md)).
- Project subagents live in `.claude/agents/`.
