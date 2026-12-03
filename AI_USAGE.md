# AI usage

I used **Claude Code** (CLI / cloud), connected to my GitHub account. The model in the main session was
Claude Sonnet 5.5 at high effort, and it worked as an orchestrator that handed jobs to the subagents. Each subagent
runs on the model set in its own prompt (`.claude/agents/`).

The project is developed test-first (see `CLAUDE.md`): `test-writer` writes the tests from the spec before the
logic exists, and `architect` / `implementer` write the logic until those tests pass.

**Contents:** [Agents](#agents) · [Tooling in the repository](#tooling-in-the-repository) ·
[How I work with the agent](#how-i-work-with-the-agent-write-review-adjust) ·
[Example: the game loop](#example-the-game-loop-plan-step-2) ·
[Example: the tournament bot](#example-the-tournament-bot-plan-step-7)

---

## Agents

| Agent | Model | Task |
|---|---|---|
| Main session | Sonnet 5.5 (high effort) | Orchestrator: talks to me, splits the work and hands it to the subagents |
| `principal-reviewer` | Opus (xhigh effort) | Judges decisions that are expensive to reverse, the plan and the finished project; read-only |
| `architect` | Opus | Designs and writes the riskiest code: game rules, the game loop, protection against a misbehaving bot, the bot strategy |
| `implementer` | Sonnet (medium effort) | Typical code from a ready design: log writer, CLI, baseline bot, adapters, Gradle configuration |
| `test-writer` | Sonnet (medium effort) | Writes the tests from the spec before the logic and checks that they fail for the right reason |
| `pre-commit-reviewer` | Sonnet; Opus for the rules core, the game loop and the bot strategy | Reviews the branch against `main`, the spec and the ADRs before every commit and pull request |
| `runner` | Haiku | Runs builds, tests, linters and simulations and returns only a short result, so long logs stay out of the expensive models |
| `chores` | Haiku | Mechanical work: docs, renames, commits, pushing branches, opening pull requests |

---

## Tooling in the repository

| Tool | What it does |
|---|---|
| Skill `git-naming` | Convention for branches, commits and PR titles, checked by the `pr-naming` workflow |
| CI (`.github/workflows/`) | `build` runs `./gradlew check` on every pull request and push to `main`; `pr-naming` checks the PR title and the branch name |
| `docs/adr/` | Architecture decision records. The agent writes them itself (the `architect` drafts, `chores` saves them) before the code they concern, `principal-reviewer` judges them, and they become *Accepted* only after I approve |
| `docs/PLAN.md` | The implementation plan and its current state, so an agent in a cleared session with a fresh context knows quickly what to do next |

---

## How I work with the agent: write, review, adjust

1. **The agents work with each other first.** Through the orchestrator the reviewers report corrections and
   the implementing agents apply them, and only then do I check the result, as the next iteration. `main` is
   protected, so the only way code got in was a pull request, opened by the agent when the code was ready
   and I asked for it.
2. **A second AI looks first.** Before a commit or PR, `pre-commit-reviewer` (Opus for the rules core, the
   game loop and the bot strategy) checks the diff against `docs/specs/game-rules.md` and the ADRs.
   For decisions that are expensive to reverse, `principal-reviewer` is asked **before** any code is written.
3. **I review.** The agent runs `./gradlew check` and reports. I read the diff myself: in the pull request
   as review comments, or in my IDE **before the commit** when the change is bigger. Nothing larger than a
   trivial fix is committed until I have looked at it.
4. **I decide what stays.** I ask for alternatives, look at them and at the consequences of each, and then
   keep, change or revert. The agent applies the change and shows the result of the checks again.
5. **The agent documents its own decisions and mine.** Each non-trivial decision, whether the agent's or one I
   made in review, is written down by the agent as an ADR in `docs/adr/` (six so far) and in the change log of
   `docs/PLAN.md`, so I review the reasoning in a pull request before the code, and an ADR is amended when
   review changes the design (as in ADR 0004 and ADR 0006).
6. **`docs/PLAN.md` carries the context.** The agent wrote the plan so that a session started with a cleared
   context can read it and continue from the right step.

---

## Example: the game loop (plan step 2)

**Command** (translated from Polish). "Next is step 2, the game loop: `Game`, `Player`, forfeits for invalid
moves and timeouts, drawing the first shooter, no compensating shot. The tests must show that the shooter
changes after MISS, HIT and SUNK alike. It is the riskiest part, so ask `principal-reviewer` about the design
before the code."

**What the agent did, and how I checked it.**

- `principal-reviewer` judged the design first. It found a gap in the spec (what happens to a valid shot
  whose `onShotResult` then times out), so the spec was fixed and the decision written down as ADR 0004
  in a separate docs PR, which I approved.
- Then the TDD cycle: API skeleton, 57 failing tests written from the spec (I checked that they all fail with
  `NotImplementedError` from `Game.play()` and not with a compile error), then the logic.
- `pre-commit-reviewer` found no blocker but two holes in the tests: "`Failed` counts like an invalid
  answer" and "the second shooter can forfeit" were not proven. The agent added the tests and then
  **mutated `Game.kt`** (for example, made `Failed` lose at once, or named the wrong winner) to show that
  each mutation fails a test. I check that evidence, not only the green run.

**What I changed in review (PR comments and the IDE).**

- Inside the game loop the agent first used `tailrec`, a generic `Answer<T>` and a generic `requestMove` with
  two lambda parameters. It was correct, but I found it too hard to read and to understand quickly. I asked
  for no generics and no function-typed parameters in the game code, and for splitting the answer type into
  three, which also keeps the answers from being mixed up. The agent replaced the generic `Answer<T>` with
  one answer type per call (`ShipAnswer`, `ShotAnswer`, `ReportAnswer`), a short `repeat` loop per phase and a
  `PlacementResult`, and amended ADR 0004 and `docs/CODE_STYLE.md` so the rule stays written down.
  I tried to keep the code idiomatic, as long as that did not hurt readability.
- Smaller review comments became rules too: names of lists and maps end in `List` and `Map`, types that are
  not obvious are written out, and `Player.placeShip` is `chooseShip` in our port, because the bot only
  proposes a ship (`Bot.placeShip` of the tournament contract stays as it is). These rules were
  **added to `docs/CODE_STYLE.md`**, which binds all agents, as review conventions (no tool enforces them).

---

## Example: the tournament bot (plan step 7)

**Command.** "Step 7 is the tournament bot. Before any code, ask `principal-reviewer` to judge the ADR 0006
design: placement tips as soft weights, a probability density with hunt and target for shooting. Then the
tests from the spec, then the logic."

**What the agent did, and how I checked it.**

- `principal-reviewer` judged the design first (go with changes). The fixed fallback layout was replaced
  by a deterministic re-plan from `ownFleet`, and the placement weights are measured against our own density
  shooter, because against `RandomBot` they show nothing. The plan and ADR 0006 were changed before any code.

**What I changed in review.**

- My review comment "production code should not have constructors for tests" led to one constructor,
  `TournamentBot(random: Random = Random.Default)`, instead of three. It still gives the public no-argument
  constructor.
- The first measurement showed that ADR 0006 had the direction of the metric wrong: it said a weight stays if
  it "lowers the mean". The metric is the number of shots our shooter needs, so a weight stays only if it
  **raises** the mean by more than two standard errors. Fixed in the harness PR (#34).
- I did **not** keep every proposal. The page with the task's tips suggests how to hide ships (for example,
  avoid the first, middle and last column, prefer vertical ships, keep ships grouped). The agent turned them
  into placement weights and measured them on 1000 paired seeds against our own density shooter. None of
  the measured tips passed the bar, and "avoid those columns" even made the fleet easier to find. The opposite
  (prefer those columns) helped by about 3.5 shots, but it was measured against one shooter only, so I kept
  the placement uniform (ADR 0006).

---

What I accept from the agent is code that I can read and explain; what I reject is clever code, even when
the tests are green.
