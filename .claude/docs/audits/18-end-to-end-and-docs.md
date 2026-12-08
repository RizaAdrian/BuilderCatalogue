# Audit 18: end to end and documentation (stretch goal 3)

- **Date:** 2026-12-08
- **Branch:** `feature/colour-substitution`. Subtasks 14–16 were committed by the owner (`ff82d51`, `8b125d8`); subtasks 17–18 are uncommitted.
- **Done by:** the main session (no production code, so no RED phase and no back-end-agent)

## Scope
1. Run the packaged jar against the live catalogue API and call all four endpoints.
2. Check the dr_crocodile answer against an independent brute-force script on freshly downloaded data.
3. Update the documentation: `CLAUDE.md`, `.claude/docs/builder-catalogue.md`, `.claude/plans/builder-catalogue-plan.md` and `FINAL-AUDIT.md`.

**Not in scope.** The root `README.md` is still the challenge text, with no answers section. Adding results there is part of the separate 11-section README subtask from the HR notes (FINAL-AUDIT, open decision 9). So `README.md` was not edited. The subtask 18 row in `subtasks.md` named "README answers"; that part moves to the README subtask.

## End-to-end run (live API)
- **Setup:** the jar `target/BuilderCatalogue-0.0.1-SNAPSHOT.jar` was built by the last `mvn -B clean package` (228 tests). It ran on port 8092 and was stopped afterwards.

| Call | Status | Result |
|---|---|---|
| `/api/users/dr_crocodile/colour-substitutions` | 200 | `{"username":"dr_crocodile","count":1,"sets":[{"name":"coffee-bar","setNumber":"625XX","totalPieces":450,"substitutions":[{"from":1,"to":2},{"from":2,"to":9},{"from":4,"to":1},{"from":8,"to":5}]}]}` |
| `/api/users/nobody-xyz/colour-substitutions` | 404 | |
| `/api/users/brickfan35/buildable-sets` | 200 | car-wash, castaway, undersea-monster: unchanged |
| `/api/users/landscape-artist/collaborators?set=tropical-island` | 200 | 60 missing pieces, `[[spaceman77]]`: unchanged |
| `/api/users/megabuilder99/custom-build?threshold=0.5` | 200 | 423 pieces, 109 kinds, the same 5 users: unchanged |

## Independent verification
- **Data:** downloaded fresh with `curl`: dr_crocodile's full inventory and all 15 sets.
- **Script:** `scratchpad/scripts/verify18.py`, outside the repo, so it is **not archived**. It shares no code with the app. Its full output is quoted below; qa-tester also re-ran the check with its own script for the review.
- **Method:** for every set that isn't already buildable, it tries every injective mapping of the set's colours onto the user's colours.
- **What it checks on the app's response:**
  - the set list equals the brute-force list, and `count` matches it
  - every `from` colour is a colour of the set, and no two colours share a target
  - no kept colour appears in `substitutions`
  - the user owns enough of every (design, new colour)
  - `totalPieces` equals the set's piece total

Result:
```
brute force new sets: ['coffee-bar']
app sets: ['coffee-bar'] count field: 1
coffee-bar scheme valid: {1: 2, 2: 9, 4: 1, 8: 5}
ALL CHECKS PASSED
```
**Limit:** this end-to-end proof covers one user, dr_crocodile, the README's question. The general rules are covered by the 400-case seeded oracle test (subtask 15) and the unit tests.

In colour names: White→Tan, Tan→Light Gray, Orange→White, Brown→Red. This is one of the 2 valid coffee-bar schemes from the planning check, and both change all 4 colours.

## Documentation changes
| File | Change |
|---|---|
| `CLAUDE.md` | Endpoint table row; the "out of scope" sentence replaced; `ColourSubstitutionController` added to the layout; algorithm note for `ColourSubstitutionFinder`/`BipartiteMatcher`; oracle test note; the new plan added to the key documents |
| `.claude/docs/builder-catalogue.md` | Endpoint row; answer 4 (coffee-bar); stretch goal 3 section marked done, with the endpoint, tests and limitation; the stale test count (139) corrected to 228; coverage updated |
| `.claude/plans/builder-catalogue-plan.md` | A dated note: the colour goal is now in scope, with a pointer to its plan |
| `.claude/docs/audits/FINAL-AUDIT.md` | The 4th answer; gate (228 tests, `mvn` instead of `./mvnw`); coverage; subtasks 14–18; deviation note; 3 new mistake rows; deviation 3 (scored review of 14–17) and new deviation 4; open decision 7 (first-commit note) and new decisions 8–10; Date and Combines lines; artefacts |

## Checks
- **Production code:** the only change during subtask 18 is the 4-line documented constructor in `ColourSubstitutionFinder` (doclint fix, below; recorded in audit 15). Apart from that, `src` is unchanged since subtask 17, and the rest of this subtask is documentation.
- Each count in FINAL-AUDIT was checked against the subtask audits:
  - tests: 23 + 41 + 7 + 11 = 82, and 146 + 82 = 228
  - deliberate defects: 2 + 6 + 4 + 5 = 17
- One miscount was caught while checking: subtask 16 had 4 defects, not 3. It was fixed before this audit.
- **Doclint (found in review round 1):** an unfiltered `javadoc -package -Xdoclint:all` over all 36 main files first gave 1 warning: `ColourSubstitutionFinder.java:37: use of default constructor, which does not provide a comment`. back-end-agent added a documented public no-arg constructor (audit 15, post-review fix). The re-run gives **0 warnings**. This is the only production change made during subtask 18: 4 lines, Javadoc and an empty constructor.
- Gate after the doc edits: `mvn -B clean package` (main session, the only Maven run): 228 tests, 0 failures, coverage check met.
- Gate after the review fixes (including the constructor): `mvn -B clean package`: **228 tests**, 0 failures, coverage check met. The rebuilt jar returned the same dr_crocodile JSON, byte for byte.

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer | 9.0 | 4 |
| qa-tester (re-ran the end to end with its own brute-force checker on fresh data: coffee-bar only, scheme valid, exactly 2 valid schemes) | 8.5 | 4 |
| **Average** | **8.75**: below 9.5, so every issue was fixed and fresh reviewers score again | |

Fixes:
| # | Issue (reviewer) | Fix |
|---|---|---|
| 1 | Doclint claim "all 30 files, 0 warnings" was never re-run for 36 files (cr) | Re-ran it: 1 real warning (undocumented default constructor in `ColourSubstitutionFinder`). back-end-agent added a documented constructor; the re-run gives 0 warnings. FINAL-AUDIT and the project doc now say 36 files. |
| 2 | FINAL-AUDIT end-to-end row said "3 endpoints" (cr, qa) | Now 4, with the 404 |
| 3 | FINAL-AUDIT promised a review section that audit 18 didn't have (cr) | This section |
| 4 | Audit 18 miscounted the FINAL-AUDIT sections it changed (cr) | Corrected |
| 5 | The gate was older than the constructor edit (qa) | Re-ran the gate (228 green) and the live check |
| 6 | Audit 18 said `src` was unchanged (qa) | Corrected: the 4-line constructor is the only production change |
| 7 | The dr_crocodile row in FINAL-AUDIT was cut off from its table by a blank line (qa) | Blank line removed |
| 8 | The FINAL-AUDIT header named the old branch (qa) | Both branches and the commit are named |
| 9 | Optional: "53/54" vs "54/55" (cr) | Clarified: they cover different subtask ranges, and both are correct |
| 10 | Optional: answers heading dated 2026-12-07 only (cr) | Both dates given |
| 11 | Optional: the verification script is not archived (cr) | Stated; its output is quoted |
| 12 | Optional: `./mvnw package` in the project doc (qa) | Note added pointing to open decision 8 |
| 13 | Optional: "23" tests in subtask 14 looked like a mismatch with audit 14's 22 (qa) | Now "22 + 1" |
| 14 | Optional: the end-to-end proof covers one user (qa) | Limit stated, with a pointer to the oracle test |

## Team review: round 2 (fresh reviewers, CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; re-ran doclint itself: 0 warnings over 36 files; checked counts against surefire and JaCoCo) | 9.7 | none |
| qa-tester (the only Maven run: 228 tests, coverage met; its own brute-force checker on fresh data agreed with the live endpoint; 404 checked) | 9.7 | none |
| **Average** | **9.7**: approved | |

Optional findings, left for the owner:
1. `CLAUDE.md` Commands and the agent docs still name `./mvnw`, which fails until `.mvn/wrapper/` is restored (FINAL-AUDIT open decision 8). (cr, qa)
2. Archive `verify18.py` in the repo to make the check reproducible. (cr)
3. Audit 17's early sections show the pre-review counts (9 tests, 226); a note there explains it. (qa)
4. The "unchanged" results for the other 3 endpoints rest on this audit's own run. (qa)
5. `docs/walkthrough.pdf` still mentions the brand (open decision 6). (cr)

Fixed during round 2: the FINAL-AUDIT coverage row now says "after subtasks 17 and 18", and FINAL-AUDIT row 18 now carries its review result.
