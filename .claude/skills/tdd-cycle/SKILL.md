---
name: tdd-cycle
description: Strict RED → GREEN → REFACTOR workflow for this Java/Maven project. Use before writing or changing any production code, for features, bug fixes and refactorings alike.
---

# TDD Cycle (CLAUDE.md §7.1, §15.0 — non-negotiable)

No production code is written without a failing test first. No exceptions for "small" changes.

## The loop, per requirement

1. **RED** — Write one test that describes one behaviour.
   - Run only that test: `./mvnw test -Dtest=ClassNameTest#methodName`
   - It MUST fail, and fail for the right reason (an assertion, or a missing method/class you are about to add). A typo, a broken import or an unrelated exception is not a valid RED: fix the test and run it again.
   - Record the failure message — it goes into the audit file.
2. **GREEN** — Write the minimum production code that makes the test pass.
   - No extra branches, parameters, or "while I'm here" improvements.
   - Run the test again → it MUST pass.
3. **REFACTOR** — Improve names, remove duplication, extract methods/classes.
   - No new behaviour in this phase.
   - Run the whole class's tests (or `./mvnw test`) → still green.
4. Repeat for the next requirement in the plan.

## Ordering tests

- Start with the simplest degenerate case (empty input, zero, null-guard), then the happy path, then edge cases, then error paths.
- One behaviour per test. Name tests as sentences: `cannotBuildWhenOnePieceIsShortByOne`.

## Bug fixes

Write a test that reproduces the bug first. Watch it fail. Then fix.

## Refactorings

Make sure the code under change is already covered. If it is not, add characterisation tests first (they pass immediately — that is expected for a refactoring), then refactor.

## Evidence to report

For every cycle, report: test name, the RED failure message, the GREEN result. Without this evidence the work is rejected (CLAUDE.md §15.0).
