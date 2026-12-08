# Audit 27: Full review of requirements and tests

- **Date:** 2026-12-08
- **Plan:** `.claude/plans/cache-and-error-fixes-plan.md` (subtask 27)
- **Owner request:** "do a full review of the requirements and tests"
- **Method:**
  - A read-only `code-reviewer` traced every requirement to the code, the tests and the README. The sources were the challenge (README §1, §2, §9, CLAUDE.md) and the recruiter's private notes (not quoted here).
  - A `qa-tester` reviewed the test suite, ran deliberate defects against the weakest-looking tests, and re-checked all four answers live with **new** independent scripts that share no code with the app.

## Requirements traceability (summary)
| Area | Status |
|---|---|
| Piece = design + colour; exact quantity, extra pieces, short by one, wrong colour, duplicates summed, empty inventory | MET: each has a named domain test |
| Unknown user or set (the 403 quirk) → 404; API down, timeout, reset or garbled → 502; incomplete or invalid data → 502; client input → 400 | MET: adapter, web and end-to-end tests |
| "Buildable" means one set at a time | MET: README §2 and `eachSetIsJudgedIndependentlyNotCumulatively` |
| Efficient lookups, pre-summed quantities, minimal HTTP calls (one detail call per id, cached, parallel, no lock) | MET |
| Stretch 1: minimal groups | MET |
| Stretch 2: each user builds the whole collection; "largest" means total pieces | MET. FINAL-AUDIT open decision 5 is now closed. |
| Stretch 3: one-to-one colour map, no merging, swaps allowed, already-buildable sets excluded | MET: unit tests, the 400-case oracle, the matcher tests |
| Test types: unit, edge-case, parameterized, integration, error handling, end to end, regression | MET. The README now names the integration and regression layers. |
| Deterministic tests separate from live checks | MET: no test calls the live API, and the README says the live answers were checked by hand |
| Business logic separate from the APIs | MET: `ArchitectureTest`, 8 rules |
| Brand name | Absent from every tracked file, the working tree and the commit messages |
| README trade-offs section; the AI "what I checked myself" line | DELIBERATELY OUT (owner decisions; FINAL-AUDIT 11) |
| Clean git history | PARTIAL: subtasks 23–27 are uncommitted (the owner commits) |

## Live re-check (new scripts, live catalogue: 11 users, 15 sets; the jar on port 8094)
| Question | Independent result | App | Match |
|---|---|---|---|
| Q1 brickfan35 | car-wash, castaway, undersea-monster | same | ✅ |
| Q2 landscape-artist, tropical-island | 60 pieces missing (21 distinct); only minimal group [spaceman77] | same, including the missing-piece list | ✅ |
| Q3 megabuilder99 at 0.5 | Exhaustive search over all 252 groups of 5: 423 total, 109 distinct, one optimum. Larger groups do worse (6 → 346 … 10 → 78) | same pieces and the same 5 users | ✅ |
| Q4 dr_crocodile | Only coffee-bar (2 valid schemes) | coffee-bar, 1→2, 2→9, 4→1, 8→5, checked valid | ✅ |

Error cases on the live jar:
- An unknown user gives 404 on all 4 endpoints, and an unknown set gives 404.
- `threshold=0`, `threshold=1.5`, `threshold=abc` and a missing `set` each give 400.

## Test-suite review
- Coverage: instructions 99.8%, **branches 100%**, lines 99.6%, methods 99.4%. Only `BuilderCatalogueApplication.main` is uncovered.
- No `@Disabled`, no order dependence. The only sleep is a 5 ms poll bounded by a deadline.
- QA's deliberate defects: 7, of which 6 were killed. **M3 survived** (exact search `<=` → `<` at the combination limit).
  - Fixed with `CustomBuildPlannerTest.exactSearchIsUsedUpToAndIncludingTheCombinationLimit`: a limit of 3 with C(3, 1) = 3 groups gives the exact 10 pieces, and a limit of 2 gives greedy's 6.
  - M3 re-run: **killed**.

## Fixes
| # | Finding (reviewer) | Fix |
|---|---|---|
| 1 | README §7 said the domain edge cases were "parameterized"; they are individual tests (cr, must-fix) | Reworded. Parameterized tests are named for combinations, thresholds and colour schemes. |
| 2 | CLAUDE.md stack tables listed Hibernate/JPA, Jakarta Validation and Testcontainers, none of them used (cr, must-fix) | They now list Spring `RestClient`, Jackson 3, "no database", and JUnit 6, AssertJ, Mockito, WireMock, ArchUnit and JaCoCo |
| 3 | `HELP.md`, a Spring Initializr leftover, was tracked (cr, must-fix) | Deleted from the working tree. The owner's commit records the deletion. |
| 4 | Integration and regression test types weren't named (cr) | One sentence in README §7 |
| 5 | Live-API separation was met only by absence (cr) | README §7 says the live answers were checked by hand against independent scripts |
| 6 | Historical plans contradicted later decisions (cr) | `e2e-tests-plan.md` notes that the JDK stub was superseded by subtask 23. `readme-plan.md` marks the cache lock and the WireMock trade-off as resolved. |
| 7 | FINAL-AUDIT open decision 5 still said the README was ambiguous (cr) | Closed: README §2 defines "largest" |
| 8 | M3 boundary survived (qa) | New test, above |
| 9 | README coverage line was stale | Updated to the numbers above |

Left for the owner:
- **(cr 6)** Tracked audits and plans still mention "the recruiter's notes".
- **(cr 7)** Commit subtasks 23–27.

Left as is:
- **(qa 2)** Two near-empty Spring-context tests. They are harmless and guard the wiring.
- **(qa 3)** Thread-state polling in the concurrency test. It is bounded and stable over 12+ runs, including on 1 and 2 CPUs.
- **(qa 4)** The collaborator pre-filter is a pure optimisation.

## Gates
| Gate | Before | After |
|---|---|---|
| `./mvnw -B clean package` | 266 tests | **267 tests**, 0 failures, coverage met |
| `src/main` | subtasks 25 and 26 | unchanged by subtask 27 |

## Team review: round 1
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (traceability) | 9.0 | 3 (fixes 1–3) |
| qa-tester (test review and live re-check) | 9.5 | none. It flagged the `HELP.md` and `readme-plan.md` changes as unexpected: they were the main session's fixes, made while it ran. |
| **Average** | **9.25**: below 9.5, so every finding was fixed or recorded, and fresh reviewers score again | |

## Team review: round 2 (fresh reviewers)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; all fixes verified; the new test pins the inclusive limit, C(3,1) = 3 → 10 vs 6; numbers 267 everywhere; brand absent; no public file quotes the private notes) | 9.6 | none |
| qa-tester (`clean package` 267; coverage matches README; `<` and `<= +1` mutants both killed; per-class counts match every §7 row) | 9.6 | none |
| **Average** | **9.6**: approved | |

QA's optional note, that the CLAUDE.md preference table still listed Hibernate and Jakarta Validation, was checked: `grep` finds no match. Both rows were replaced by fix 2. The remaining optional points (private-notes mentions in tracked audits and plans, uncommitted work) are left to the owner, as listed above.
