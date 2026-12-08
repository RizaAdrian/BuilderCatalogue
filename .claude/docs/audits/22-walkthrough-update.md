# Audit 22: Walkthrough brought up to date

- **Date:** 2026-12-08
- **Branch:** `feature/colour-substitution` (uncommitted)
- **Done by:** the main session. Documentation only, so there is no RED phase.
- **Plan:** `.claude/plans/e2e-and-walkthrough-plan.md`
- **Owner request:** "add everything in the walkthrough.html"

## What was stale
`docs/walkthrough.html` was written on 7 December for Q1–Q3. It still had all of the following:
- 139 tests and the old coverage figures
- dr_crocodile listed as "out of scope"
- the error table from before subtask 12 (500 for upstream failures, leaked exception text, a missing parameter not in problem+json)
- 10 subtasks
- "the scored review wasn't run"
- a "what next" that proposed colour substitution

## Changes
| Area | Change |
|---|---|
| Structure | New **§9 Q4: colour substitution**. The later sections are renumbered (old 9–18 become 10–19), and every "section N" cross-reference is updated by script and then checked against its target. Contents has 19 entries. |
| §9 Q4 (new) | The plan's 8 rules with their reasons (same numbering as `colour-substitution-plan.md`); why matching replaces the factorial permutation search; the greedy trap and the augmenting path; a `tryAssign` excerpt (from the code, with one explanatory comment added); cost; details (original colour tried first, early exits, only changed colours in the response, with the live JSON); strict TDD and the oracle |
| Cover | Lead mentions Q4; branch `feature/colour-substitution`, 8 December; stats 4/4, 244 tests in 19 classes, lines 98.7% (branches 99.4%) |
| §1, §2 | Q4 row in the question table; Q4 answer block (coffee-bar, the scheme with colour names and ids, 2 valid schemes, car-wash and lunar-module excluded); dates explained |
| §3 | Diagram: the domain box lists `ColourSubstitutionFinder` and `BipartiteMatcher` (box made taller), and the web box lists `ColourSubstitutionController`. Package table and "Why hexagonal" (149 of 244) updated. |
| §4, §5 | 502 added to the error sentence; "each question" instead of "all three" |
| §11 Inbound | 4th endpoint row; separate controller explained; error table updated to today's behaviour (verified live in subtask 19): threshold=half, missing `set`, 502, plus a known-limitation row for bad catalogue data |
| §12 Wiring | The two new beans |
| §13 Testing | Per-class table regenerated from the surefire reports: 19 classes, 244 tests. Q4 test highlights. New *End-to-end tests* subsection, including the pinning finding. The defect table extended with subtasks 12–17 and 21 (78 defects, 76 caught). |
| §14 Verification | Re-check on 8 December; Q4 brute-force scripts; two Q4 rows; the e2e snapshot pins the answers offline |
| §15 Quality | 244 tests; coverage 99.2 / 99.4 / 99.4 / 98.7; Javadoc on 36 files; the wrapper |
| §16 Limits | Row 1 rewritten (what subtask 12 fixed and what is still open); row 2 cites the e2e evidence; row 7 added ("largest collection" ambiguity, FINAL-AUDIT open decision 5) |
| §17 Process | 22 subtasks in the table; the scored-review deviation stated precisely (not run for 01–11 and 13; run for 12 and from 14); 4 more mistakes (impossible RED input, concurrent Maven builds, the `@Nested` 0-test command, stale audit counts) |
| §18 Q&A | The 502 answer corrected; "what next" now leads with the cache lock; "four endpoints"; 149 domain tests; 3 new questions (why matching, why not the fewest changes, why a stub in e2e) |
| §19 Run | 244 tests; the 4th curl; plans folder; footer dated |
| FINAL-AUDIT | Header date and branch lines, "Combines 01–22", deviation 4 range, defect total, row 21 round 2, row 22, open decision 6 (the PDF is now also out of date) |

## Verification
| Check | Result |
|---|---|
| Numbers vs. sources | Test counts per class from `target/surefire-reports` (sum 244); coverage from `jacoco.csv`; answers, defect counts, subtasks and mistakes from FINAL-AUDIT and audits 12–21 |
| Defect totals | Old table 54 / 53, plus 13 (1/1), 14 (2/2), 15 (6/6), 16 (4/4), 17 (5/5) and 21 (6/5) = **78 / 76**. Subtask 12 was strict TDD and is listed without defects. |
| Uncovered code | `jacoco.csv`: only `CatalogueApiAdapter` (4 lines, 1 branch) and `BuilderCatalogueApplication` (`main`), matching the existing "What's uncovered" text |
| HTML | Tag-balance parse: 0 mismatches; section numbers 1–19 in order; Contents has 19 entries; every `href="#…"` resolves; every "section N" link names its target's number |
| Stale text | Scripted search of the visible text for 139, "85 of", "three answers / questions / endpoints", "30 main", 98.2, "Out of scope", the old branch: none left |
| Brand name | Case-insensitive grep for the toy-brick brand (audit 13's term): 0 matches |
| Rendering | No headless browser on this machine, so there is no screenshot. The diagram coordinates were checked by hand: the domain box is now y 150–306, and the port.out box starts at 310. |

## Not done
`docs/walkthrough.pdf` was not regenerated (the plan's open question). It is out of date and still has 3 brand mentions (FINAL-AUDIT open decision 6).

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; Q4 section checked against `ColourSubstitutionFinder` and `BipartiteMatcher`, including 151,200 = 10!/4!, k ≤ 6 and m = 10 on the snapshot; every number, the error table, the SVG geometry and the cross-references traced) | 9.4 | 3 |
| qa-tester (`./mvnw clean package` 244; every per-class count and coverage figure matched; jar on :8080: all 4 run commands and the 5 error requests matched the walkthrough, including both JSON bodies; mechanical checks; diff read line by line, nothing lost) | 9.5 | none |
| **Average** | **9.45**: below 9.5, so every issue was fixed and fresh reviewers score again | |

Fixes:
| # | Issue (reviewer) | Fix |
|---|---|---|
| 1 | §16 said no limitation affects the answers, but row 7 says the Q3 answer could differ (cr, must-fix) | "…as currently defined; #7 depends on how Q3 is read". The FINAL-AUDIT open-decisions heading was aligned the same way. |
| 2 | "Both controllers are deliberately thin. It binds…" (cr, must-fix) | "They bind…" |
| 3 | No review recorded for subtask 22 yet (cr, must-fix, bookkeeping) | This section; FINAL-AUDIT row 22 and `subtasks.md` updated after the final round |
| 4 | 7 rules vs. the plan's 8, so the numbering didn't match (cr) | Rule 7 "each set is judged on its own" added; one scheme per set is rule 8 |
| 5 | "Every subtask ended with deliberate defects" (cr) | "Every subtask that changed or added code" |
| 6 | "A colour with no candidate" is not an early exit in the code (cr) | Reworded: an early exit applies only to already-buildable sets and to more set colours than user colours; an empty candidate list just leaves the matching incomplete |
| 7 | "85 domain tests" next to 149 elsewhere (cr) | "85 domain tests at that point" |
| 8 | Audit 21 cited walkthrough §9 and §15, renumbered since (cr) | Updated to §10 and §16, with a note |

Optional, left as they are (qa): "Statements" and "Functions" are CLAUDE.md §7.2's names for JaCoCo's instructions and methods. The 502 and bad-data rows can't be triggered against the live API; they are covered by the e2e tests and unit tests. The PDF is stale (open decision 6).

## Team review: round 2 (fresh reviewers, CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; all 8 round-1 fixes confirmed; Q4 section, numbers, error table, SVG and links traced again) | 9.4 | 2 one-line text errors |
| qa-tester (counts and coverage vs. surefire and jacoco; jar on :8080: run commands, error table and both JSON bodies matched; 8 rules match the plan in order; defect table summed; stale-text scan) | 9.6 | none |
| **Average** | **9.5**: approved | |

Fixed after round 2:
1. **(cr, must-fix)** "Every subtask that changed or added code" contradicted the "—" row for subtask 12. It now says "…except subtask 12 (strict TDD from the start)".
2. **(cr, must-fix)** `CatalogueApiDtos` has **10** records, not 11. Counted in the source. The error dated from the 7 December version.
3. **(qa)** §17 "53 of 54 caught" next to the table's 76 of 78. It now says "53 of 54 caught in subtasks 02–10, and 76 of 78 across all subtasks".
4. **(cr)** "rejected before matching" became "before the matching starts". The size check is inside `matchAll`, after the candidate scan.
5. **(cr)** FINAL-AUDIT deviation 3 now says subtasks 14–22 each passed the scored review. Row 22 and `subtasks.md` record this review.

Left as they are (optional): the "Statements" and "Functions" labels (CLAUDE.md §7.2's names); the 502 and bad-data rows can't be triggered live; the stale PDF (open decision 6); no rendering check (no headless browser).
