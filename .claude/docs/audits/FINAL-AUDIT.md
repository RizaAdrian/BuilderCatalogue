# Final audit — Builder Catalogue Challenge

- **Date:** 2026-12-07, updated 2026-12-08 with subtasks 11, 12 and 13
- **Branch:** `feature/builder-catalogue` (no commits; all changes are in the working tree)
- **Combines:** audits 01–13 in this folder

## Outcome
| README question | Answer (live API, independently verified) |
|---|---|
| Which sets can **brickfan35** build? | **car-wash, castaway, undersea-monster** |
| Who can **landscape-artist** collaborate with on **tropical-island**? | **spaceman77**, the only user who alone covers the 60 missing pieces (21 kinds) |
| Largest custom build **megabuilder99** can design that ≥50% of the others can complete | **423 pieces (109 kinds)**, buildable by 5 of 10 users: arts-n-bricks, captain-pieces, dr_crocodile, technical-spike and wizard13. The optimum is unique among the 252 candidate groups. |

The dr_crocodile colour-substitution stretch goal was out of scope by agreement.

On 2026-12-08, subtask 11 re-verified all three answers against the live API with a separate script that shares no code with the app. They are unchanged.

## Final state
| Gate | Result |
|---|---|
| `./mvnw clean package` | ✅ 146 tests, 0 failures, coverage check met, jar `BuilderCatalogue-0.0.1-SNAPSHOT.jar` built |
| Coverage (minimum / target / actual) | statements 80 / 90 / **98.9%**; branches 75 / 85 / **99.1%**; functions 80 / 90 / **99.3%**; lines 80 / 90 / **98.3%** |
| Coverage enforcement | JaCoCo `check` bound to `package`. Proven to fail the build below a minimum. |
| Architecture | 8 ArchUnit rules; each one was proven to fail on a real violation |
| Javadoc (§12.2) | All 30 main files, unfiltered doclint: 0 warnings |
| End to end | The packaged jar against the live API: all 3 endpoints return 200. Errors: 404 for an unknown user or set; 400 for a bad or missing parameter; 502 when the catalogue API fails. All errors are `ProblemDetail` responses, with no exception text in them. |
| Independent check | A brute-force Python solution with no shared code: identical answers, piece lists compared entry by entry. Repeated in subtask 11 with raw data downloaded by `curl`; the custom-build search was widened to every group size ≥ 5. |

## Subtask summary
| # | Subtask | Tests added | Deliberate defects (caught / total) | Key result |
|---|---|---|---|---|
| 01 | Baseline and tooling | — | — | Baseline green; JaCoCo 0.8.16 added |
| 02 | `Inventory`, `Piece` | 38 | 4 / 4 | `domain.model` at 97.3% |
| 03 | `BuildabilityCalculator` | 7 | 3 / 3 | "Each set judged independently" made explicit |
| 04 | `CollaborationFinder`, `Combinations` | 25 | 5 / 6 | The survivor was a predicted equivalent (performance-only filter) |
| 05 | `CustomBuildPlanner` | 15 | 7 / 7 | A shortcut counter-example; greedy's limitation pinned |
| 06 | Application services | 8 | 7 / 7 | Fail-fast loading verified with call-counting fakes |
| 07 | Outbound adapter | 24 | 9 / 9 | `get*` → `fetch*`; tests use real JSON fixtures |
| 08 | Inbound web adapter | 13 | 9 / 9 | HTTP contract pinned |
| 09 | Architecture rules | 8 rules | 8 / 8 | Every rule proven non-vacuous |
| 10 | End to end and coverage gate | — | 1 / 1 | Answers verified; gate enforced |
| 11 | Requirements verification | — | — | All README answers re-verified independently; 4 observations raised |
| 12 | Error response fixes | round 1: +2, 2 made stricter, 1 replaced; round 2: +6 runs (A, B ×3, C, D) | — (true TDD: 4 / 4 tests failed first) | Observations 1–3 from audit 11 fixed: `ProblemDetail` for a missing parameter, no exception text, 502 for upstream failures |
| 13 | Brand name removal | — | 1 / 1 (`ArchitectureTest` still bites after the package move) | Project renamed to BuilderCatalogue; no brand mention left in any text file |
| | **Total** | **146** (including `contextLoads`) | **54 / 55** (+ M1 and M2 in audit 12) | |

## Process deviations (CLAUDE.md)
1. **§15.0 TDD first, approved by the project owner.**
   - What happened: the main code was written before reading CLAUDE.md, and the owner chose to keep it and add tests afterwards.
   - How it was made up for: every subtask deliberately broke its code to prove the tests can fail (53/54 caught, 1 predicted equivalent).
   - Subtask 12 was new code, and it followed strict TDD with no deviation: the tests were written first and seen to fail, then the code was written, then refactored.
2. **§16.1 plan location.** The plan-mode tool wrote the first draft to `~/.claude/plans/`. The plan of record lives in the project. The stray file was left in place, pending a decision.
3. **§15.3 team review (score ≥ 9.5) not run.** The multi-agent review cycle wasn't carried out, including for subtasks 11 and 12. Instead, the owner reviewed every subtask in person, as the "IMPORTANT" section of CLAUDE.md requires. The `code-reviewer` and `qa-tester` agents (CLAUDE.md §15.6, added 2026-12-08) ran it on subtask 12: round 1 averaged 9.3, then round 2 averaged **9.6** after fixes, which is approved. Subtasks 01–11 and 13 have no scored review. **The owner should decide whether to run it on them before merging.**

## Mistakes made during the work, and how each was caught
| Subtask | Mistake | Caught by | Fix |
|---|---|---|---|
| Setup | Code written before reading CLAUDE.md | The owner | Deviation recorded; tests added afterwards with deliberate-defect checks |
| 02 | Javadoc claimed complete, but doclint had been filtered to changed files | An unfiltered doclint run in 06 | Fixed in 06; correction note added to audit 02 |
| 05 | A wrong expected value (assumed greedy matched exact) | Working the test through by hand before running it | Test data replaced |
| 05 | A false floating-point claim (0.3 × 10 is exactly 3.0) | A deliberate defect the intended test didn't catch | A verified case was found (0.07 × 100) and the test rewritten |
| 05 | An unmeasured performance claim in Javadoc | Self-review | Claim removed |
| 06 | A mutation that didn't compile was nearly counted | A compile-error check | Re-run with a qualified name |
| 07 | BSD `sed` lacks `\b`, so the rename silently did nothing | A grep afterwards | Redone with `perl` |
| **07** | **zsh didn't word-split `$FILES`: no backups, and 9 mutations piled up in the source** | `cp` errors and a final "NOT RESTORED" check | Undone in reverse with assertions; full-file comparison; suite green; mutation run redone safely; memory note saved |
| 10 | A wrong summary count of deliberate defects (63/61/2 instead of 54/53/1) | Tallying the audits before writing this file | Corrected in `builder-catalogue.md` |
| 11 | The first verification script hung inside Python's `urllib` and produced no output | It had no output after several minutes | The data was downloaded with `curl` (with timeouts) and the check was run offline |

## Open decisions for the project owner (none changes today's answers)
1. **Error handling and validation** (audits 06, 08, 09, 10, 12). Partly done in subtask 12: upstream failures now return 502; a missing or malformed parameter now returns a `ProblemDetail` without exception text. Still open:
   - add `spring-boot-starter-validation` and validate the threshold before loading users
   - validate the base URL at startup
   - replace the broad `IllegalArgumentException` → 400 mapping
   - bad upstream data (`IllegalStateException` in `CatalogueMapper`) still returns a 500
   - return 504 for timeouts instead of 502 (optional)
   - set `spring.mvc.problemdetails.enabled=true` so other framework errors (e.g. 405, 415) also use `ProblemDetail`
2. **Cache lock** (audit 07). Move the HTTP fetch out of `ConcurrentHashMap.computeIfAbsent`. On Java 21 that pins virtual threads and serialises fetches within a bin.
3. **Tiny thresholds** (audit 05). Require at least 1 user when threshold·n < 1e-9.
4. **`Combinations.count`** (audit 04). It saturates early (e.g. C(62,31)). Harmless for its only caller.
5. **What "largest collection" means** (audit 11). The README is ambiguous. The app measures size by total piece count, as the plan documents. Measuring by distinct pieces could give a different answer.
6. **Brand name** (audit 13). Re-export or delete `docs/walkthrough.pdf`, which still has 3 mentions. Rename the project folder and name the repo `BuilderCatalogue`. Run `git add` again on `README.md` and `CLAUDE.md`. Keep `HR take-aways.MD` out of the repo.
7. **Merge readiness:**
   - the §15.3 scored team review
   - the first commit
   - whether to delete the stray `~/.claude/plans/…` file
   - the empty-history parent `Documents/.git` repository noted at `git init`

## Artefacts
- Plan: `.claude/plans/builder-catalogue-plan.md`
- Documentation: `.claude/docs/builder-catalogue.md`
- Subtasks: `.claude/tasks/subtasks.md`
- Audits: `.claude/docs/audits/01-…13-*.md` and this file
- Agents and skills: `.claude/agents/`, `.claude/skills/` (CLAUDE.md §15.6)
