# AI usage

Agent: **Claude Code** (CLI / web), model Claude Sonnet 5.5 in the main session; subagents run on the
models set in their prompts (`principal-reviewer` and `architect` on Opus, `implementer`, `test-writer` and
`pre-commit-reviewer` on Sonnet, `runner` and `chores` on Haiku).

The project is developed test-first (see `CLAUDE.md`): `test-writer` writes the tests from the spec before the logic exists, and `architect` / `implementer` write the logic until those tests pass.

## Tooling in the repository

| Tool | What it does |
|---|---|
| Subagents (`.claude/agents/`) | `architect`, `implementer`, `test-writer`, `runner`, `pre-commit-reviewer`, `principal-reviewer`, `chores` split the work by risk and cost |
| Skill `git-naming` | Branch, commit and PR title convention, meant to be checked by the `pr-naming` workflow (disabled, #29) |
| CI (`.github/workflows/`) | The build workflow exists, but its pipelines are disabled (#29); `./gradlew check` is run locally |

## How I work with the agent: write, review, adjust

1. **The agent writes, I review.** The agent proposes the change, runs `./gradlew check` and reports.
   I read the diff myself: in the pull request as review comments, or in my IDE **before the commit** when
   the change is bigger. Nothing larger than a trivial fix is committed until I have looked at it.
2. **A second AI looks first.** Before a commit or PR a reviewer subagent (`pre-commit-reviewer`, on Opus
   for the rules core and the game loop) checks the diff against `docs/specs/game-rules.md` and the ADRs.
   For decisions that are expensive to reverse, `principal-reviewer` is asked **before** any code is written.
3. **I decide what stays.** I ask for alternatives ("show me this with `when`"), look at them in the IDE
   and keep, change or revert. The agent applies the change without committing and shows the result of the
   checks again.

## Example: the game loop (plan step 2)

**Command** (translated from Polish). "Next is step 2, the game loop: `Game`, `Player`, forfeits for invalid moves and timeouts,
drawing the first shooter, no compensating shot. The tests must show that the shooter changes after MISS, HIT
and SUNK alike. It is the riskiest part, so ask `principal-reviewer` about the design before the code."

**What the agent did, and how I checked it.**

- `principal-reviewer` judged the design first. It found a gap in the spec (what happens to a valid shot
  whose `onShotResult` then times out), so the spec was fixed and the decision written down as ADR 0004
  in a separate docs PR, which I approved.
- Then the TDD cycle: API skeleton, 57 failing tests written from the spec (I checked they all fail with
  `NotImplementedError` from `Game.play()` and not with a compile error), then the logic.
- `pre-commit-reviewer` found no blocker but two holes in the tests: "`Failed` counts like an invalid
  answer" and "the second shooter can forfeit" were not proven. The agent added the tests and then
  **mutated `Game.kt`** (for example, made `Failed` lose at once, or named the wrong winner) to show that
  each mutation fails a test. I check that evidence, not only the green run.

**What I changed in review (PR comments and the IDE).**

- The first version used `tailrec`, a generic `Answer<T>` and a generic `requestMove` with two lambda
  parameters. It was correct and I found it too hard to read. I asked for no generics and no
  function-typed parameters in the game code; the agent replaced them with one answer type per call
  (`ShipAnswer`, `ShotAnswer`, `ReportAnswer`), a short `repeat` loop per phase and a `PlacementResult`,
  and amended ADR 0004 and `docs/CODE_STYLE.md` so the rule stays written down.
- Smaller review comments became rules too: map names end in `Map`, types that are not obvious are
  written out, and `Player.placeShip` is `chooseShip` in our port, because the bot only proposes a ship
  (`Bot.placeShip` of the tournament contract stays as it is).
- I did **not** keep every proposal: I looked at a `when` instead of two `if`s in `placeNextShip` and
  went back to the `if` version.

## Example: the tournament bot (plan step 7)

**Command.** "Step 7 is the tournament bot. Before any code, ask `principal-reviewer` to judge the ADR 0006
design: placement tips as soft weights, a probability density with hunt and target for shooting. Then the
tests from the spec, then the logic."

**What the agent did, and how I checked it.**

- `principal-reviewer` judged the design first (go with changes). The fixed fallback layout was replaced
  by a deterministic re-plan from `ownFleet`, and the placement weights are measured against our own density
  shooter, because against `RandomBot` they show nothing. The plan and ADR 0006 were changed before any code.

**What I changed in review.**

- The owner's review comment "production code should not have constructors for tests" led to one constructor,
  `TournamentBot(random: Random = Random.Default)`, instead of three. It still gives the public no-argument constructor.
- The first measurement showed that ADR 0006 had the direction of the metric wrong: it said a weight stays if
  it "lowers the mean". The metric is the shots our shooter needs, so a weight stays only if it **raises** the
  mean by more than two standard errors. Fixed in the harness PR (#34).

What I accept from the agent is code that I can read and explain; what I reject is clever code, even when
the tests are green.
