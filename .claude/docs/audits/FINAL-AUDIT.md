# Final audit — Builder Catalogue Challenge

- **Date:** 2026-12-07, updated 2026-12-08 with subtasks 11–13, subtasks 14–18 (stretch goal 3, colour substitution) and subtasks 19–22 (README, Maven wrapper, end-to-end tests, walkthrough)
- **Branch:** subtasks 01–13 were done on `feature/builder-catalogue` and are now committed on `main` (`8777ceb`). Subtasks 14–22 are on `feature/colour-substitution`: 14–15 committed as `ff82d51`, 16 as `8b125d8` (by the owner); 17–22 are uncommitted.
- **Combines:** audits 01–22 in this folder

## Outcome
| README question | Answer (live API, independently verified) |
|---|---|
| Which sets can **brickfan35** build? | **car-wash, castaway, undersea-monster** |
| Who can **landscape-artist** collaborate with on **tropical-island**? | **spaceman77**, the only user who alone covers the 60 missing pieces (21 kinds) |
| Largest custom build **megabuilder99** can design that ≥50% of the others can complete | **423 pieces (109 kinds)**, buildable by 5 of 10 users: arts-n-bricks, captain-pieces, dr_crocodile, technical-spike and wizard13. The optimum is unique among the 252 candidate groups. |
| What new sets can **dr_crocodile** build by substituting colours? | **coffee-bar** (one set). The scheme returned is White→Tan, Tan→Light Gray, Orange→White, Brown→Red. It is one of exactly 2 valid schemes, and both change all 4 colours. |

The colour-substitution goal was out of scope at first. The owner brought it into scope on 2026-12-08 (subtasks 14–18). Subtask 18 re-verified its answer: live endpoint vs. an independent brute-force script on freshly downloaded data. It also confirmed that the other three answers are unchanged.

On 2026-12-08, subtask 11 re-verified all three answers against the live API with a separate script that shares no code with the app. They are unchanged.

## Final state
| Gate | Result |
|---|---|
| `./mvnw clean package` | ✅ **244 tests** (228 before subtask 21), 0 failures, coverage check met, jar `BuilderCatalogue-0.0.1-SNAPSHOT.jar` built. There were 146 after subtask 13. Subtasks 14–18 used Homebrew `mvn` 3.9.16 while `.mvn/wrapper/` was missing; the wrapper was restored in subtask 19 (open decision 8), and the gate has run through `./mvnw` since. |
| Coverage (minimum / target / actual) | statements 80 / 90 / **99.2%**; branches 75 / 85 / **99.4%**; functions 80 / 90 / **99.4%**; lines 80 / 90 / **98.7%** (after subtasks 17 and 18) |
| Coverage enforcement | JaCoCo `check` bound to `package`. Proven to fail the build below a minimum. |
| Architecture | 8 ArchUnit rules; each one was proven to fail on a real violation |
| Javadoc (§12.2) | All **36** main files, unfiltered doclint (`javadoc -package -Xdoclint:all`): **0 warnings**. Re-run in subtask 18: the first run found 1 warning (`ColourSubstitutionFinder` had no documented constructor), which was fixed (audit 15, post-review fix). |
| End to end | The packaged jar against the live API: all 4 endpoints return 200 (the 4th, `/colour-substitutions`, re-checked in subtask 18, with 404 for an unknown user). Errors: 404 for an unknown user or set; 400 for a bad or missing parameter; 502 when the catalogue API fails. All errors are `ProblemDetail` responses, with no exception text in them. |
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
| 14 | `BipartiteMatcher` (Kuhn's matching) | 23 (22 + 1 owner-approved validation-order test after review) | 2 / 2 (greedy without augmenting paths; early exit before validation) | Strict TDD. A RED test with an impossible input was caught in GREEN and fixed by qa-tester. Review avg 9.55. |
| 15 | `ColourSubstitution` + `ColourSubstitutionFinder` | 41 (incl. the 400-case seeded brute-force oracle test) | 6 / 6 | Rules 1–8 pinned. The oracle agreed on 400/400 cases. Review avg 9.55. |
| 16 | Use case, service, wiring | 7 | 4 / 4 (2 in GREEN, 2 in review round 1) | Fail-fast before loading sets. Review round 1 avg 9.3, fixed; round 2 avg 9.5. |
| 17 | Web endpoint `/colour-substitutions` | 11 | 5 / 5 | Separate controller, so `CatalogueController` stayed untouched. Live smoke check: coffee-bar. Review round 1 avg 9.25, fixed; round 2 avg 9.6. |
| 18 | End to end and docs | — | 1 doclint check (1 warning → 0) | Live endpoint vs. two independent brute-force scripts on fresh data: identical. The other 3 answers are unchanged. Docs updated; doclint re-run on 36 files. Review round 1 avg 8.75, fixed; round 2 avg 9.7. |
| 19 | README rewrite + Maven wrapper | — | — | `README.md` in the 11 recruiter sections, every claim checked live and against the code. Maven wrapper restored (owner decision). Review round 1 avg 9.3, fixed; round 2 avg 9.55. |
| 20 | README §10/§11 | — | — | §10 says only how the AI tooling is configured; §11 moved to `docs/walkthrough.html` (owner decision). Review avg 9.55. |
| 21 | End-to-end tests | 16 | 5 / 6 (the 6th is equivalent on the recorded data and caught by `ColourSubstitutionControllerTest`) | App on a random port over real HTTP against a JDK stub catalogue replaying a recorded live snapshot; the 4 answers, 404/400/502 and caching. It also showed the virtual-thread pinning of the cache (audit 21). Review round 1 avg 9.35, fixed; round 2 avg 9.5. |
| 22 | Walkthrough update | — | — | `docs/walkthrough.html`: a new Q4 section (sections renumbered 1–19), and every number, table and claim brought up to date with subtasks 11–21. Review round 1 avg 9.45, fixed; round 2 avg 9.5. |
| | **Total** | **244** (146 + 82 + 16) | **54 / 55** before subtask 14 (+ M1 and M2 in audit 12); **17 / 17** in subtasks 14–17; **5 / 6** in subtask 21 (1 equivalent on the data) | |

## Process deviations (CLAUDE.md)
1. **§15.0 TDD first, approved by the project owner.**
   - What happened: the main code was written before reading CLAUDE.md, and the owner chose to keep it and add tests afterwards.
   - How it was made up for: every subtask deliberately broke its code to prove the tests can fail (53/54 caught in subtasks 02–10, 1 predicted equivalent; 54/55 once subtask 13's check is included, as in the summary total).
   - Subtask 12 was new code, and it followed strict TDD with no deviation: the tests were written first and seen to fail, then the code was written, then refactored.
2. **§16.1 plan location.** The plan-mode tool wrote the first draft to `~/.claude/plans/`. The plan of record lives in the project. The stray file was left in place, pending a decision.
3. **§15.3 team review (score ≥ 9.5) not run.** The multi-agent review cycle wasn't carried out, including for subtasks 11 and 12. Instead, the owner reviewed every subtask in person, as the "IMPORTANT" section of CLAUDE.md requires. The `code-reviewer` and `qa-tester` agents (CLAUDE.md §15.6, added 2026-12-08) ran it on subtask 12: round 1 averaged 9.3, then round 2 averaged **9.6** after fixes, which is approved. Subtasks 01–11 and 13 have no scored review. **The owner should decide whether to run it on them before merging.** Subtasks 14–22 each passed it (see the summary table and each audit).
4. **No deviation in subtasks 14–22.** They followed strict TDD (qa-tester RED → back-end-agent GREEN/REFACTOR), the scored team review, and owner approval after each subtask. Subtasks 18–20 and 22 are documentation only, so they have no RED phase. Subtask 21 added tests for existing behaviour; its RED phase is shown by deliberate defects (audit 21).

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
| 14 | A RED test (determinism) used an input with no possible matching, so a correct implementation could never pass it | back-end-agent in GREEN stopped and reported instead of editing the test | The main session verified it; qa-tester fixed only that input |
| 16 | The main session ran `mvn test` while qa-tester ran `mvn clean package`; the shared `target/` gave 111 `NoClassDefFoundError`s | qa-tester's failed run, then a clean re-run | Lesson recorded: one Maven run at a time; later rounds let only one agent run Maven |
| 14–17 | Audit counts went stale after review fixes (168 vs. 169; 214/9 vs. 217/10) | code-reviewer | Corrected in each audit |

## Open decisions for the project owner (none changes today's answers as currently defined; decision 5 depends on how Q3 is read)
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
6. **Brand name** (audit 13). Re-export or delete `docs/walkthrough.pdf`, which still has 3 mentions and is now also out of date (it predates subtasks 20–22; the HTML is current). Rename the project folder and name the repo `BuilderCatalogue`. Run `git add` again on `README.md` and `CLAUDE.md`. Keep `HR take-aways.MD` out of the repo.
7. **Merge readiness:**
   - the §15.3 scored team review
   - the first commit
   - whether to delete the stray `~/.claude/plans/…` file
   - the empty-history parent `Documents/.git` repository noted at `git init`
   - The first commit now exists on `main` (`8777ceb`). The colour-substitution work is on `feature/colour-substitution`: subtasks 14–16 are committed (`ff82d51`, `8b125d8`); 17–22 are uncommitted. The branch is not pushed and not merged.
8. **Maven wrapper**: **resolved in subtask 19** (owner decision 2026-12-08). It was found broken at subtask 14: `.mvn/wrapper/` was missing from disk and from the commit. Restored with `mvn -N wrapper:wrapper -Dtype=only-script -Dmaven=3.9.16`, which adds only `.mvn/wrapper/maven-wrapper.properties`; `mvnw` is unchanged, and `mvnw.cmd` was restored after the plugin changed only its line endings. `./mvnw -B clean package`: 228 tests, coverage met.
9. **README**: **done in subtask 19.** The root `README.md` got the 11 sections from the recruiter notes and all 4 answers. In subtask 20 (owner decision) §10 was cut to the AI configuration and §11 moved to `docs/walkthrough.html`, leaving 10 sections.
10. **Colour substitution follow-ups** (audits 14–17, all optional):
   - return colour names from `/api/colours`
   - return the scheme with the fewest changes (Hungarian algorithm) instead of any valid one
   - the minor test polish listed in each audit

## Artefacts
- Plans: `.claude/plans/builder-catalogue-plan.md`, `.claude/plans/colour-substitution-plan.md`, `.claude/plans/readme-plan.md`
- Documentation: `.claude/docs/builder-catalogue.md`
- Subtasks: `.claude/tasks/subtasks.md`
- Audits: `.claude/docs/audits/01-…22-*.md` and this file
- Agents and skills: `.claude/agents/`, `.claude/skills/` (CLAUDE.md §15.6)
