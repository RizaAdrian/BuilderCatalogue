---
name: quality-gates
description: The mandatory pre- and post-implementation checks for this Maven project (compile, test, package with JaCoCo coverage) and how to report them. Use before starting work and before declaring any task done.
---

# Quality Gates (CLAUDE.md §15.0.1, §15.2)

Run from the project root with the Maven wrapper.

| Gate | Command | Must |
|---|---|---|
| Type check | `./mvnw -q compile` | no errors |
| Tests | `./mvnw test` | 0 failures, 0 errors |
| Build + coverage | `./mvnw package` | succeeds; the JaCoCo `check` (≥80% instructions/lines/methods, ≥75% branches) passes |
| Lint | — | none configured; skip |

The coverage report is at `target/site/jacoco/index.html` (CSV: `target/site/jacoco/jacoco.csv`).

## Before implementation

1. Run all gates. Record the test count and coverage numbers as the **baseline snapshot**.
2. If anything fails, STOP and report it. Do not start new work on a red baseline.

## After implementation

1. Run all gates again.
2. Compare with the baseline: test count must be ≥ baseline, coverage must not drop below the thresholds, no previously passing test may fail.
3. If an existing test fails, your change is wrong: revert it, do not edit the existing test to make it pass (unless the task explicitly approves a behaviour change).

## Never

- `-DskipTests`, `-Dmaven.test.skip`, `-Djacoco.skip`, `--no-verify`, `@Disabled` to get green.

## Report format

```
Gate        Before        After
compile     ✅            ✅
test        ✅ 84 tests   ✅ 91 tests
package     ✅            ✅
coverage    L 92% B 86%   L 93% B 87%
```
