# Battleships recruitment task

A Kotlin implementation of the battleships game and a tournament bot (recruitment task for
Jakdojade). The full task text is in [docs/TASK.md](docs/TASK.md).

## What is in the repository

The repository is at an early stage: tooling and documentation only, no application code yet.

- `docs/TASK.md` – the original task description.
- `.claude/agents/` – project subagents (architect, implementer, test-writer,
  pre-commit-reviewer, principal-reviewer, runner, chores).
- `.claude/skills/git-naming/` – the git naming convention (see below).
- `.github/workflows/pr-naming.yml` – CI check for PR titles and branch names.

This file grows as the project does.

## Working in the repository

- `main` is protected: no direct pushes. Everything goes in through pull requests,
  squash-merged, with the required `check` passing.
- Naming of branches, commits and pull request titles: use the `git-naming` skill
  ([.claude/skills/git-naming/SKILL.md](.claude/skills/git-naming/SKILL.md)).
