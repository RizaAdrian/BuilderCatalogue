# Audit 01 — Baseline and tooling

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
1. Run the CLAUDE.md §15.0.1 quality gates on the current code before changing anything.
2. Add coverage measurement (CLAUDE.md §7.2).

## Pre-change quality gates
| Gate | Command | Result |
|---|---|---|
| Type check | `./mvnw compile` | ✅ exit 0 |
| Tests | `./mvnw test` | ✅ exit 0, 1 test run, 0 failures (`BuilderCatalogueApplicationTests.contextLoads`) |
| Build | `./mvnw package` | ✅ exit 0, `target/BuilderCatalogue-0.0.1-SNAPSHOT.jar` built |
| Lint | n/a | No linter configured; skipped as CLAUDE.md §15.0.1 allows |

## Change
`pom.xml`: added `org.jacoco:jacoco-maven-plugin:0.8.16`.
- Executions: `prepare-agent`, and `report` bound to the `test` phase.
- Reports go to `target/site/jacoco/` (`index.html`, `jacoco.csv`, `jacoco.xml`).
- Technology check (CLAUDE.md §1): 0.8.16 is the latest release on Maven Central, last updated 2026-10-26. It is actively maintained and supports Java 21.
- **Not added yet:** the `check` goal that would fail the build below 80% lines / 75% branches. Coverage is 17% today, so it would break every build until the tests exist. It is planned for subtask 10.

## Post-change quality gates
| Gate | Command | Result |
|---|---|---|
| Type check, tests, build | `./mvnw clean package` | ✅ exit 0, 1 test, 0 failures, jar built, JaCoCo report generated |

No existing behaviour changed: the only diff is a build plugin, and the test results are identical before and after.

## Baseline coverage (before any new tests)
| Package | Lines | Branches |
|---|---|---|
| `org.work.buildercatalogue` | 1/3 (33.3%) | 0/0 |
| `adapter.in.web` | 6/29 (20.7%) | 0/0 |
| `adapter.out.catalogue` | 9/73 (12.3%) | 0/22 |
| `application.service` | 14/25 (56.0%) | 0/0 |
| `config` | 16/16 (100%) | 0/0 |
| `domain.exception` | 0/4 (0%) | 0/0 |
| `domain.model` | 0/73 (0%) | 0/22 |
| `domain.service` | 12/115 (10.4%) | 1/64 |
| **Total** | **58/338 (17.2%)** | **1/108 (0.9%)** |

Target after subtask 10: ≥ 80% lines and ≥ 75% branches.

## Observations
- **Existing warning:** "A Java agent has been loaded dynamically (byte-buddy-agent …)".
  - It appears in the baseline test run, before JaCoCo was added. It comes from Mockito's inline mock maker in `spring-boot-starter-test`.
  - It's harmless today but will become an error in a future JDK. Left unchanged because it is out of scope.
  - Possible follow-up: configure Mockito as a `-javaagent` in Surefire.
- No commits made. The branch contains only working-tree changes.

## Files changed
- `pom.xml`
- `.claude/docs/audits/01-baseline-and-tooling.md` (this file)
- `.claude/tasks/subtasks.md` (status)
