# Audit 21: End-to-end tests

- **Date:** 2026-12-08
- **Branch:** `feature/colour-substitution` (uncommitted)
- **Plan:** `.claude/plans/e2e-and-walkthrough-plan.md` ("Subtask 21 design")
- **Done by:** `qa-tester` wrote the test; the main session recorded the fixtures, ran the deliberate defects and wrote this audit. `src/main` is unchanged.

## Finding: there were no end-to-end tests
Before this subtask, nothing sent a real HTTP request through every layer:
- `BuilderCatalogueApplicationTests` uses `@SpringBootTest` in the MOCK environment, so there is no server, and it never calls the catalogue.
- The web tests use standalone MockMvc over stubbed use cases.
- The adapter tests use `MockRestServiceServer`, with no real HTTP.

## What was added
| File | Contents |
|---|---|
| `src/test/java/org/work/buildercatalogue/CatalogueEndToEndTest.java` | 11 tests in 3 `@Nested` classes (Answers 4, Errors 5, Caching 2) |
| `src/test/resources/e2e-catalogue/` | Recorded snapshot of the live catalogue API: `users.json`, `sets.json`, `user/{id}.json` (11), `set/{id}.json` (15). 252 KB. |
| `.claude/docs/audits/21-fetch-e2e-catalogue.sh` | The script that recorded it (run from the project root) |

How the test works:
- **Stub catalogue:** a JDK `com.sun.net.httpserver.HttpServer` on port 0 serves the six API routes from the snapshot.
  - The by-username and by-name summaries are the matching list entry, the same as the live API.
  - Unknown names and ids get 403 with the HTML page, as on the live API.
  - The username `broken-user` gets 500 with a secret error text, for the 502 test.
  - Requests are counted per path, thread-safely.
- **The app:** `@SpringBootTest(RANDOM_PORT)`, with `@DynamicPropertySource` pointing `catalogue.api.base-url` at the stub. Requests go over real HTTP through `java.net.http.HttpClient`, and responses are read with Jackson 3.
- **Dependencies:** no new Maven dependency. The build stays offline.

Tests:
- **Answers:** brickfan35 → [car-wash, castaway, undersea-monster]; landscape-artist + tropical-island → not alone, 60 missing, [["spaceman77"]]; megabuilder99 @ 0.5 → 423 pieces, 109 kinds, 10 others, the 5 users; dr_crocodile → coffee-bar 625XX 450, 1→2, 2→9, 4→1, 8→5.
- **Errors:** unknown user → 404 problem+json (the stub answered 403 HTML); unknown set → 404; missing `set` → 400; `threshold=1.5` → 400 with the domain message; the stub's 500 → 502 "The catalogue API is unavailable" with no stub text in the body.
- **Caching:** a repeated request makes no new `/api/set/by-id/*` calls, and every set detail is fetched exactly once.

## Snapshot provenance
- Recorded 2026-12-08 from `https://d30r5p5favh3z8.cloudfront.net` with the script above: 11 users, 15 sets.
- The live `by-username/brickfan35` answer was checked: it is exactly the list entry, which is how the stub derives summaries.
- Case-insensitive grep of the fixtures for the toy-brick brand (the term from audit 13): 0 files.
- The recorded data gives the same four answers as README §4, asserted by the tests.

## TDD evidence
These tests cover behaviour that already exists, so they passed once they compiled. `qa-tester`'s first draft had two compile errors in the test itself (a Jackson type and a non-existent AssertJ method), which it fixed. As with the oracle in subtask 15, the RED phase is shown by **deliberate defects** in `src/main`. For each one: back up the file, apply the defect with an assertion that it matched exactly once, run `./mvnw -B -q test -Dtest=CatalogueEndToEndTest`, restore the file, and check the restore with `cmp`.

| # | Defect | E2E result |
|---|---|---|
| a | `CatalogueApiClient`: a 403 no longer means "not found" | **2 fail**: `unknownUserIsNotFound…403`, `unknownSetIsNotFound` |
| b | `CatalogueMapper`: inventory colour parsed +1 | **3 fail**: brickfan35, landscape-artist, dr_crocodile answers. megabuilder99 still passes: shifting every user's colours equally doesn't change the element-wise minimum. |
| c | `CatalogueApiAdapter`: set details not cached | **2 fail**: both caching tests |
| d | `CatalogueResponses`: list `scheme()` instead of `changes()` | **Survived.** This is equivalent on the recorded data: coffee-bar changes all 4 of its colours, so both lists are identical. `ColourSubstitutionControllerTest.keptColoursAreAbsentFromSubstitutions` catches it (audit 17). |
| e | `GlobalExceptionHandler`: 502 → 500 | **1 fails**: `catalogueFailureIsBadGatewayWithoutUpstreamDetails` |
| f | `CatalogueResponses`: `from` and `to` swapped | **1 fails**: the dr_crocodile answer |

Result: **5 of 6 caught**. The survivor is equivalent on this data and is covered by a unit test. After all runs, `git diff --stat src/main` was the same as before (the uncommitted subtask 17–18 changes only).

## Gates
| Gate | Before | After |
|---|---|---|
| `./mvnw -B clean package` | 228 tests, coverage met (subtask 19/20) | **239 tests**, 0 failures, BUILD SUCCESS (the JaCoCo check fails the build if a minimum is missed) |
| Coverage (`jacoco.csv`) | instructions 99.15, branches 99.35, lines 98.68, methods 99.41 | unchanged: the e2e tests go through code the unit tests already cover |
| E2E class run time | — | about 2 s, including the context start |
| `ArchitectureTest` | 8 green | 8 green (it imports main classes only) |

## Docs updated
- **README:** §3 says 239 tests; §7 says 239 and has a new "End to end" row.
- **`CLAUDE.md`:** the "Test doubles" note mentions the e2e test and its fixtures.
- **Project doc:** the test count and the e2e test.
- **FINAL-AUDIT:** rows 20 and 21, the total of 239, and the "Combines" range.

## Known gaps (by design or optional)
- No live-API test in the suite. That is deliberate: the build must not need the network.
- 502 is exercised through a user lookup and a set lookup (by name). A 500 on a by-id call goes through the same handler and is covered in `CatalogueControllerTest`.
- The snapshot can drift from the live API. The tests then still pass, because they pin the recorded data. Re-record with the script and re-check the answers.

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only) | 9.2 | 1: incomplete Javadoc on test helpers (§12.2) |
| qa-tester (full build 239; 3 stable runs; ran together with `BuilderCatalogueApplicationTests`; reproduced defects a and c; no network; no brand in the fixtures) | 9.5 | none |
| **Average** | **9.35**: below 9.5, so every issue was fixed and fresh reviewers score again | |

Fixes (`qa-tester`, test file only):
| # | Issue (reviewer) | Fix |
|---|---|---|
| 1 | Javadoc incomplete on helpers (cr, must-fix) | Every method, helper and record has a summary and `@param` / `@return` / `@throws` |
| 2 | The stub served one request at a time, so the app's parallel fan-out never arrived concurrently (cr) | The stub uses an executor (`newCachedThreadPool`, shut down in `@AfterAll`). See the finding below for why it is not virtual threads. |
| 3 | The 500 was signalled by a sentinel body (cr) | `route()` returns `StubResponse(status, contentType, body)` |
| 4 | No timeouts on test requests (cr) | 30 s per request, 10 s connect timeout |
| 5 | Awkward test name; the missing-`set` test checked only the status (cr) | Renamed `megabuilder99LargestBuildIs423PiecesForFiveUsers`; problem+json, status and detail asserted |
| 6 | The `..` path guard overstated (cr) | A strict UUID allow-list; anything else gets the 403 page |
| 7 | Gaps (qa): user cache not asserted; 502 only through the user lookup; 404 only on one endpoint | New: `repeatedRequestDoesNotFetchUserDetailsAgain`; `catalogueFailureOnSetLookupIsBadGatewayWithoutUpstreamDetails` (by-name `broken-set` → 500 → 502, no secret text); `unknownUserIsNotFoundOnEveryEndpoint` (parameterized over the other 3 endpoints) |

### Finding: the cache pins virtual threads, now shown in a test
With the stub on virtual threads (`newVirtualThreadPerTaskExecutor`), the e2e tests failed intermittently: 10 s read timeouts, which the app reports as 502. A thread dump showed why:
- `CatalogueApiAdapter` does blocking HTTP inside `ConcurrentHashMap.computeIfAbsent`.
- On Java 21 that pins each fetching virtual thread to its carrier.
- The stub's virtual threads share the same carrier pool (8 here), so they got no carrier to run on.

This is the known limitation already documented in the `CatalogueApiAdapter` Javadoc and in the walkthrough (§10 callout, §16 limitation 2, numbered after subtask 22's renumbering: "HTTP inside `computeIfAbsent`", and the cache trade-off). It now has concrete evidence. In production the catalogue is remote, so the effect is reduced parallelism (about one fetch per CPU), not a deadlock. `src/main` was not changed (no behaviour change without approval). The fix is still the one proposed: cache futures, or fetch outside the lock. The stub uses platform threads, so the test still exercises concurrent arrival.

After the fixes: `CatalogueEndToEndTest` has **16 test executions** (Answers 4, Errors 9 including 3 parameterized, Caching 3). 3 consecutive runs: 16/16 each. `./mvnw -B clean package`: **244 tests**, coverage met (unchanged: 99.15 / 99.35 / 98.68 / 99.41). `git diff --stat src/main` is unchanged. Docs updated to 16 / 244. Where earlier sections of this audit say 11 or 239, they describe the state before round 1.

## Team review: round 2 (fresh reviewers, CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; all 7 round-1 fixes confirmed in the code; the pinning finding and the platform-thread stub judged sound) | 9.4 | 1: "Errors 10" should be 9 |
| qa-tester (`./mvnw clean package` 244; the E2E class run 10 times, 16/16 each, about 2 s; defects re-run: (a) now fails 5 tests, up from 2, because of the new parameterized 404 test; (c) on the user cache fails the new user-cache test; (e) fails both 502 tests; all restored and checked with `cmp`) | 9.6 | none |
| **Average** | **9.5**: approved | |

Fixed after round 2: the sub-count is now "Errors 9" (4 + 9 + 3 = 16).

Optional, left as they are:
- No Javadoc on the `@Test` methods and `@Nested` classes. That matches every other test class; the names describe the behaviour. (cr)
- The static `HttpClient` is never closed, and the stub executor would leak if the stub failed to start. Both are negligible in a test JVM. (cr)
- The `isPositive()` checks use cumulative counts. The before/after equality is what proves the caching. (cr)
- The defect table above still shows the round-1 counts; (a) now catches 5. (qa)
- The tests rely on the stub using platform threads, because of the documented pinning limitation in `src/main`. (qa)
