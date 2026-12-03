# AI usage

I used **Claude Code** (CLI / cloud), connected to my GitHub account. The main session ran on Claude Sonnet 5.5
(high effort) and orchestrated seven project subagents from `.claude/agents/`, each on the model set in its own
prompt: `architect` and `principal-reviewer` (Opus) for the riskiest code and for design review, `implementer`,
`test-writer` and `pre-commit-reviewer` (Sonnet) for ordinary code, tests and review, `runner` and `chores`
(Haiku) for builds and mechanical work.

The project is test-first (see `CLAUDE.md`): tests are written from the spec before the logic. For a risky
decision the agent drafts an ADR in `docs/adr/` and `principal-reviewer` judges it before any code exists;
`pre-commit-reviewer` checks every diff against the spec and the ADRs before a pull request. Then I read the diff
(PR comments, or my IDE for bigger changes), decide what stays, and the agent applies it. `main` is protected, so
everything went in through pull requests that the agent opened when I asked.

---

## Example 1: the game loop

**Command** (translated from Polish). "Next is the game loop: `Game`, `Player`, forfeits for invalid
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

## Example 2: the tournament bot

**Command.** "Next is the tournament bot. Before any code, ask `principal-reviewer` to judge the ADR 0006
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
  the placement uniform (ADR 0006). A later measurement against a second, parity-hunting shooter flipped
  that gain to a loss, which confirmed the decision.

---

## Time, cost and results

**Time.** The task estimates 2-4 hours; this took longer on purpose (see "Scope" in the README). Git
shows the span: first commit 2026-12-01 12:16, last 2026-12-04 00:43 (#45), with commits in 27 different
clock hours up to that point. My own effective working time: about 1 day.

**What the work consisted of.** Up to #45: 45 pull requests, 43 merged, 2 closed without merging. About
1.5k lines of production code and about 10k lines of tests.

| Group | PRs | Content |
|---|---|---|
| Needed for the task | 15 | contract, build and lint, rules core, game loop, bot guard, log writer, random bot, CLI, the bot, README, sample log |
| Supporting | 24 | rules spec, ADRs, plan, agent and CI setup, documentation polish (including the mutable-collection-state refactor, #44, and the docs fixes of #45) |
| Beyond the task | 4 | log validator (test code only), placement measurement harness and two measurements |
| Closed without merging | 2 | #38 (custom detekt rules for the naming convention: too heavy for one rule); #42 (superseded by #43 before merge) |

The 28 merged PRs outside the first group are what stretched the work; the README names the validator and the
measurements as extra.

**What the agent got wrong and what review caught** (counted from PR comments and the change log of
`docs/PLAN.md`, so it is a floor, not a full audit):

- **About 30 inline review comments from me on 7 of the 43 merged PRs**, 20 of them on the first rules PR. Most
  led to a change.
- **5 defects of substance that reached a pull request**: the neighbour function returned off-board cells; a
  `grantsExtraShot` function for a rule that does not exist (it always returned `false`), which the agent first
  defended wrongly; an executor with no shutdown in the bot guard; the log validator written as production code
  although only tests use it; the wrong direction of the metric in ADR 0006 (found by running the first measurement).
- **4 of 4 design reviews by `principal-reviewer` recorded in the plan asked for changes before any code**
  (plan, game loop, bot guard, tournament bot). The plan review alone gave 4 findings and 9 non-blocking ones.
  I did not count the findings of `pre-commit-reviewer` per PR.

---

What I accept from the agent is code that I can read and explain; what I reject is clever code, even when
the tests are green.
