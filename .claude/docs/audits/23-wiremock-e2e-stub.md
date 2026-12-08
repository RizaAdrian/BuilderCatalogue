# Audit 23: WireMock replaces the JDK stub in the end-to-end tests

- **Date:** 2026-12-08
- **Branch:** `feature/colour-substitution` (uncommitted; subtasks 17–21 were committed by the owner as `982a8b9`)
- **Plan:** `.claude/plans/e2e-tests-plan.md` ("Subtask 23")
- **Owner decision:** "let go with the wireMock". Chosen: the in-process WireMock library, not a Testcontainers container, and replace the JDK stub rather than keep both.
- **Done by:**
  - main session: the dependency, the deliberate defects, one test fix, docs and this audit
  - `qa-tester`: the test rewrite and the 4 new tests
- `src/main` is unchanged.

## Changes
| File | Change |
|---|---|
| `pom.xml` | `org.wiremock:wiremock-standalone:3.13.2`, test scope (the shaded jar, so no Jetty or Jackson clash with Spring Boot 4.2) |
| `CatalogueEndToEndTest.java` | The JDK `HttpServer`, executor, counters, `StubResponse` and UUID allow-list are replaced by a `WireMockServer` on a dynamic port (see below). 4 new tests in a `NetworkFailures` group. |

How WireMock is set up:
- **Lifecycle:** started in a static initializer and stopped in `@AfterAll`. `@DynamicPropertySource` sets `base-url` and a 2 s `read-timeout`.
- **Routes from the snapshot:** each list entry gets its by-username or by-name route (the entry itself) and its by-id route (the detail fixture).
- **Not found:** a priority-10 catch-all returns 403 `text/html` with the recorded page.
- **Failure routes:** `broken-user` and `broken-set` return 500.
- **Counting:** request counts come from WireMock's journal.

New tests. Each uses its own username, and each expects 502 with "The catalogue API is unavailable" and no upstream text:
- `slowCatalogueIsBadGatewayAfterTheReadTimeout`: a 6 s delay against the 2 s read timeout (4 s at first; widened in review round 1). The test also asserts 2 s ≤ elapsed < 6 s.
- `connectionResetByCatalogueIsBadGateway`: `Fault.CONNECTION_RESET_BY_PEER`.
- `invalidJsonFromCatalogueIsBadGateway`: 200 with a body that isn't JSON. The test also checks the body text isn't echoed back.
- `malformedChunkFromCatalogueIsBadGateway`: `Fault.MALFORMED_RESPONSE_CHUNK`.

All 16 earlier executions and their assertions are kept.

## Version choice
`3.13.2` (November 2025) is the latest stable WireMock. `4.0.0` is still beta (beta.44, November 2026), so it isn't used. CLAUDE.md §1 asks for "updated within 6 months", and the 3.x line doesn't meet that, because development has moved to 4.x. Recorded as a known trade-off: move to 4.0 when it is final.

## TDD evidence
The behaviour already exists, so RED is shown by deliberate defects in `src/main`. For each one: back up the file, apply the defect (asserted to match exactly once), run `./mvnw -B -q test -Dtest=CatalogueEndToEndTest`, restore, and check with `cmp`.

| # | Defect | Result |
|---|---|---|
| a | `BeanConfig`: no read timeout | **Survived at first.** The slow route answered `{}` late. Without a timeout the app received it and failed on the empty summary anyway: 502, for the wrong reason. **Test fixed (main session):** the late answer is now brickfan35's real summary, so without a timeout the request would return 200, and the test checks the elapsed time. Re-run: **caught** (`slowCatalogueIsBadGatewayAfterTheReadTimeout`). |
| b | `GlobalExceptionHandler`: 502 → 500 | **6 fail**: both earlier 502 tests and the 4 new ones |
| c | `CatalogueApiClient`: 403 no longer means "not found" | **5 fail**: the unknown-user, unknown-set and 3 parameterized 404 tests. WireMock reproduces the quirk. |
| d | `CatalogueApiAdapter`: set details not cached | **2 fail**: both set-caching tests |
| e | `CatalogueMapper`: inventory colour +1 | **3 fail**: the brickfan35, landscape-artist and dr_crocodile answers |
| f | `CatalogueResponses`: `from` and `to` swapped | **1 fails**: the dr_crocodile answer |

Result: **6 of 6 caught** after the test fix. `git diff --stat src/main` is empty afterwards.

## Gates
| Gate | Before (baseline today) | After |
|---|---|---|
| `./mvnw -B clean package` | 244 tests, green; still 244 with only the dependency added | **248 tests**, 0 failures, "All coverage checks have been met" |
| Coverage | 99.15 / 99.35 / 98.68 / 99.41 | unchanged (instructions / branches / lines / methods) |
| E2E class | 16 executions, about 2 s | 20 executions, about 5 s (2 s of it is the timeout case); `qa-tester` ran it 3 times, green each time |

## Docs updated
- **README §3 and §7:** 248 tests; the end-to-end row now says WireMock, 20 tests, and the network-failure cases.
- **`CLAUDE.md`:** the "Test doubles" line names WireMock.
- **Project doc:** 248 tests, 20 end-to-end.
- **FINAL-AUDIT:**
  - the gate row and the total
  - row 23 and the defect totals
  - "Combines" and the branch and commit lines
  - deviations 3 and 4

## Known gaps
- A timeout on a *parallel* by-id fetch is not tested end to end. Every new failure case is on a by-username lookup. `CatalogueApiAdapter.await` rethrows the `RestClientException` cause, so it should also give 502; the adapter unit tests cover that propagation.
- The slow test relies on a 2 s vs. 4 s margin. The elapsed-time check makes a slow machine show up as a clear failure rather than a false pass.

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; diff vs. HEAD; stub fidelity, the 16 earlier cases, the new tests, lifecycle, Javadoc, dependency, doc numbers) | 9.3 | 1: a doc still said "149 of the 244 tests" |
| qa-tester (`./mvnw clean package` 248; E2E class 5 runs plus 1 combined run, all green, about 5 s; defects (a) no read timeout, (b) 502 → 500, (c) its own choice, upstream text leaked into the 502 detail: all caught; all 13 old methods present, 17 now; only `wiremock-standalone:3.13.2:test` new in the dependency tree; docs all match) | 9.5 | none |
| **Average** | **9.4**: below 9.5, so every issue was fixed and fresh reviewers score again | |

Fixes:
| # | Issue (reviewer) | Fix |
|---|---|---|
| 1 | A stale count: "149 of the 244 tests" (cr, must-fix) | 248 |
| 2 | The slow test's upper bound left only 2 s of margin above the timeout (cr, qa) | `SLOW_DELAY` is 6 s: the margin is 4 s, and the class time is unchanged (about 5 s), because the 502 still comes at the 2 s timeout |
| 3 | Two journal helpers did the same query (cr) | One helper, `findStubRequests(pathRegex)`; counts use `.size()`. The `RequestPattern` import is gone. |
| 4 | Builder helpers not named `create…` (cr, CLAUDE.md §2.2) | `createJsonResponse`, `createForbiddenHtmlResponse`, `createServerErrorResponse` |
| 5 | Padded `@param` columns (cr) | Normalised |

Left as is: no end-to-end test for a timeout on a parallel by-id fetch (known gap above; covered by the adapter unit tests); the stale PDF and the untracked `docs/` (open decision 6).

After the fixes: `./mvnw -B clean package` gives **248 tests**, coverage met, and an E2E class time of 4.99 s. Defects (a) no read timeout, (c) 403 and (d) set cache were re-run: all caught, all restored with `cmp`, and `git diff --stat src/main` is empty.

## Team review: round 2 (fresh reviewers, CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; all 5 round-1 fixes confirmed; stub fidelity, preserved assertions, the new tests, numbers) | 9.4 | 2: the tracking row still "in progress"; the CLAUDE.md §1 version trade-off not visible in the final docs |
| qa-tester (`./mvnw clean package` 248; 5 runs plus a cold-start run of `NetworkFailures` alone (4.75 s, bounds held); defects (a) no read timeout, (b) no user cache, (c) upstream text leaked into the 502 detail: all caught; docs all match) | 9.6 | none |
| **Average** | **9.5**: approved | |

Fixed after round 2:
1. **(cr)** `subtasks.md` row 23 now records the review.
2. **(cr)** The version trade-off is now in the project doc: 3.13.2 is the last stable 3.x, 4.0 is beta, and 3.x misses the "updated within 6 months" rule, so the plan is to move to 4.0 once it is final.
3. **(cr)** 6 lines over 120 characters wrapped.
4. **(cr, §2.2)** `listEntry` renamed to `findListEntry`.
5. **(qa)** Round-1 fix 5 had missed the aligned `@param` in that helper; now normalised.

Gate after these fixes: `./mvnw -B clean package` gives **248 tests**, 0 failures, coverage met; `src/main` unchanged; no line over 120 characters in the test.
