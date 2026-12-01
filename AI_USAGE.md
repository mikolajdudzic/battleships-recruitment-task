# AI usage

Agent: **Claude Code** (CLI / web), model Claude Sonnet 5.5 in the main session; subagents run on cheaper
or stronger models as set in their prompts.

The project is developed test-first (see `CLAUDE.md`): `test-writer` writes the tests from the spec before the logic exists, and `architect` / `implementer` write the logic until those tests pass.

## Tooling in the repository

| Tool | What it does |
|---|---|
| Subagents (`.claude/agents/`) | `architect`, `implementer`, `test-writer`, `runner`, `pre-commit-reviewer`, `principal-reviewer`, `chores` split the work by risk and cost |
| Skill `git-naming` | Branch, commit and PR title convention, enforced by the `PR naming` workflow |
