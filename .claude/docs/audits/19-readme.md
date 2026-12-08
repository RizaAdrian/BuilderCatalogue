# Audit 19: README rewrite

- **Date:** 2026-12-08
- **Branch:** `feature/colour-substitution` (uncommitted)
- **Done by:** the main session. Documentation only, so there is no RED phase.
- **Plan:** `.claude/plans/readme-plan.md`

## Scope
The root `README.md` was the challenge statement. It is rewritten into the 11 sections from the recruiter's notes:
1. Problem
2. Assumptions
3. How to Run
4. Results
5. Architecture
6. Algorithm & Complexity
7. Testing
8. Error Handling
9. Stretch Goals
10. AI Usage
11. Trade-offs & Future Improvements

It includes all 4 answers (moved here from subtask 18). No code changed.

## Verification
| Check | Result |
|---|---|
| Answers vs. FINAL-AUDIT and audit 18 | The same 4 answers, numbers, set numbers and colour names |
| Test counts per layer vs. `target/surefire-reports` | domain 149 (incl. the oracle), application 13, catalogue adapter 24 (17 + 7), web 30 (20 + 10), context 4, ArchUnit 8: **228** |
| Coverage claim vs. `jacoco.csv` | ~99% on every metric (99.2 / 99.4 / 98.7 / 99.4) |
| Packaged jar on the default port 8080, every README `curl` example | All 4 return 200 with the documented answers |
| Error table, live | unknown user 404 `User not found: …`; unknown set 404 `Set not found: …`; missing `set` 400 `Required query parameter 'set' is missing`; `threshold=abc` 400 `Invalid value for parameter 'threshold'`; `threshold=1.5` 400 `threshold must be in (0, 1], was 1.5` |
| `mvn clean package` | Run in subtask 18's final gate: 228 tests, coverage met. No code has changed since. |
| `mvn test -Dtest=InventoryTest` | Exit 0 |
| Single-method example | See the finding below |
| Brand name | Case-insensitive grep of `README.md`: 0 matches |

## Finding during verification
- **What happened:** `-Dtest=InventoryTest#methodName` (the form in the first draft, and in `CLAUDE.md`'s Commands) **runs 0 tests and still reports success** when the method sits in a `@Nested` class. Every `InventoryTest` method does.
- **README fix:** the example now uses a top-level method (`BipartiteMatcherTest#…`: 1 test run). It also shows the nested form, `'InventoryTest$Construction#builderMergesRepeatedPieces'` (1 test run), with a one-line warning.
- **Not changed:** `CLAUDE.md` has the same example. It is outside this subtask's scope and is left for the owner (open item below).

## Decisions
- **How to Run** gives `mvn` and states that `./mvnw` is broken (FINAL-AUDIT open decision 8). It does not pretend the wrapper works.
- **AI Usage** is factual, taken from the audits. A marked placeholder is left for the owner's own account of what they checked personally. The recruiter notes say the candidate must own this, so it is not invented.
- **Trade-offs** cover the recruiter's discussion points:
  - a million sets
  - an SQL schema with indexes
  - the cache
  - WireMock vs. `MockRestServiceServer`
  - no live tests in the suite

## Open items for the owner
1. Fill in the "What I checked myself" placeholder in README §10.
2. `CLAUDE.md` Commands: `./mvnw test -Dtest=InventoryTest#methodName` silently runs 0 tests (nested classes); consider the README's wording.
3. Restoring the Maven wrapper would let the README's How to Run use `./mvnw`.

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only) | 9.1 | 3 |
| qa-tester (ran the build, the jar on :8080, all curl examples, the error cases and the test commands: everything matched) | 9.5 | none |
| **Average** | **9.3**: below 9.5, so every issue was fixed and fresh reviewers score again | |

Fixes:
| # | Issue (reviewer) | Fix |
|---|---|---|
| 1 | The config table said the timeouts are in `application.properties`; their defaults are `@DefaultValue` in `CatalogueApiProperties` (cr) | The table now says where each default is set |
| 2 | "Bad upstream data gives 500" was incomplete: a domain-rejected value gives 400 (cr) | Error Handling now has a "known limitation" row with both cases (malformed colour: 500, unhandled `IllegalStateException`; negative count: 400, the `IllegalArgumentException` mapping). "Next improvements" points to it. Verified in `CatalogueMapper` and `GlobalExceptionHandler`. |
| 3 | The owner placeholder in §10 (cr) | **Owner decision: line removed.** The rest of §10 stays factual. |
| 4 | Optional: the "wrapper broken" note looked unfinished (cr) | **Owner decision: wrapper restored.** `mvn -N wrapper:wrapper -Dtype=only-script -Dmaven=3.9.16` added only `.mvn/wrapper/maven-wrapper.properties` (wrapper 3.3.4, the same as the existing `mvnw`). `mvnw` is unchanged. `mvnw.cmd` was regenerated with CRLF line endings only (text identical), so the committed file was restored. `./mvnw -v` gives Maven 3.9.16. `./mvnw -B clean package` gives 228 tests, coverage met. README How to Run now uses `./mvnw`; the note and the "restore the wrapper" item are removed; FINAL-AUDIT open decision 8 is marked resolved. |
| 5 | Optional: the three `-Dtest` lines were heavy (cr) | Two commands; the `@Nested` hint moved to a one-line note |
| 6 | Optional: "a single user suffices" is about the data (cr) | The complexity cell now names the unused `maxGroupSize` bound and labels the data remark as such |
| 7 | Optional: the SQL anti-join needs the quantity condition (cr) | `quantity >= set_pieces.quantity` added |
| 8 | Optional: "about 99%" without numbers (qa) | Per-metric figures given |
| 9 | Optional: record the observed counts of the test commands (qa) | Via the wrapper: `-Dtest=InventoryTest` runs 27; `'InventoryTest$Construction#builderMergesRepeatedPieces'` runs 1; plain `InventoryTest#builderMergesRepeatedPieces` runs 0 and still reports success (qa-tester's run) |
| 10 | Open item 2 of this audit: `CLAUDE.md`'s single-method example runs 0 tests | Fixed with the owner's approval of the wrapper/CLAUDE.md update: the example now names the `@Nested` class, with the warning |

Gate after the fixes: `./mvnw -B clean package`: **228 tests**, 0 failures, coverage met. The documented test commands were re-run via `./mvnw` (27 and 1 tests).

## Team review: round 2 (fresh reviewers, CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; confirmed all 10 round-1 fixes and every technical claim against the code) | 9.6 | none |
| qa-tester (`./mvnw -v` gives 3.9.16; `./mvnw clean package` gives 228 tests and coverage met; jar on :8080 with all curl examples and error cases matching; test commands ran 27 / 1 / 0) | 9.5 | 1 (stale FINAL-AUDIT line) |
| **Average** | **9.55**: approved | |

Fixed after round 2:
1. **(qa, must-fix)** The FINAL-AUDIT gate row still said `./mvnw` fails. It now says the gate runs through `./mvnw` since subtask 19.
2. **(cr)** README §10 overstated the process: it said every subtask was scored by two reviewer agents. Corrected to the record: subtasks 12 and 14–19 were scored, and 1–11 and 13 were not. The owner reviewed every subtask.
3. **(cr)** README §2 referred to "the README example", which no longer exists. The example from the challenge statement is now restated inline.
4. **(qa)** "peacock-farm is 224 pieces short" was not in FINAL-AUDIT. Checked on freshly downloaded data: brickfan35's shortfalls are 0, 0, 0 (the 3 buildable sets), then **224 (peacock-farm)** and 239 (coffee-bar). Confirmed.

Optional, left for the owner:
- Commit `.mvn/wrapper/maven-wrapper.properties` with this work; the wrapper broke before because it was never committed. (cr)
- `docs/walkthrough.html` / `.pdf` are untracked and not referenced in the README; open decision 6 (brand mentions in the PDF) still applies. (qa)
