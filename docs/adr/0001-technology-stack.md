# ADR 0001: Technology stack

- **Status:** Accepted (section on the bot source set amended by ADR 0003)
- **Date:** 2026-12-01

## Context

The project is a one-shot CLI that plays one battleships game and writes a log, plus a
tournament bot. The organiser copies the bot into their engine, so it can use only the
`Bot` contract (`jd.mg.ships.tournament.api`) and the Kotlin stdlib. The task
([TASK.md](../TASK.md)) requires Kotlin and a project structure with `build.gradle.kts`,
and says the main game logic and bot strategy must live in our code. External libraries
may play only a supporting role.

The project has no HTTP, no database, no runtime configuration and no long-running process.

## Decision

- **Language:** Kotlin on the JVM, with the JDK 21 toolchain. Kotlin is required by the task.
  JDK 21 is the current LTS.
- **Build:** Gradle with Kotlin DSL (`build.gradle.kts`) and the `application` plugin, so
  `./gradlew run` plays one game. The Gradle wrapper is committed, so a fresh clone builds
  without a local Gradle install. The task's project structure requires this.
- **Versions:** `build.gradle.kts` and the Gradle wrapper (`gradle/wrapper/`) are the
  source of truth. Docs do not repeat version numbers.
- **Framework:** none. Constructor injection is enough to wire the rules core, players and
  logger, and to inject `Random` and `Clock`. A framework would also be dead weight in a
  bot that must be portable without extra libraries.
- **Runtime dependencies:** none. The game logic and bot strategy are our own code.
- **Tests:** JUnit 5. kotest property testing is allowed in test scope only. Test
  dependencies never reach the bot, so they do not affect portability.
- **Quality:** ktlint for formatting (configured in `.editorconfig`) and detekt for static
  analysis (configured in `detekt.yml`), both wired into `./gradlew check`. Both skip
  `Bot.kt` (package `tournament.api`), because it is the organiser's contract and stays
  untouched.
- **Out of scope:** Docker, UI, multiple Gradle modules, a database for statistics.

## Rejected alternatives

- **Spring:** part of the hiring company's stack, but unnecessary for this task. Spring
  exists for web, persistence and configuration, and the project has none of those. It
  would add startup cost and dependencies, and the bot could not use it anyway.

## Consequences

- A fresh clone needs only a JDK. `./gradlew run`, `./gradlew test` and `./gradlew check`
  cover the whole workflow.
- Wiring is explicit in code. There are no annotations, classpath scanning or reflection.
- Any new runtime dependency breaks this decision and needs a new ADR.
- `./gradlew check` runs the tests, ktlint and detekt. The `Bot.kt` contract is excluded
  from both tools.
- Follow-up: the rule that the bot package depends only on `tournament.api` and the Kotlin
  stdlib was to be enforced by a separate source set. [ADR 0003](0003-package-structure.md)
  replaces that with an import-scanning test.
