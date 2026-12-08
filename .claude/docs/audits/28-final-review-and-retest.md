# Audit 28: Final full review and retest

- **Date:** 2026-12-08
- **Branch:** `feature/colour-substitution` (uncommitted)
- **Plan:** `.claude/plans/cache-and-error-fixes-plan.md` (subtask 28)
- **Owner request:** "do a full review and retest all tests"
- **Done by:** `code-reviewer` (read-only, whole codebase) and `qa-tester` (the only Maven user) in parallel; fixes by the main session.

## Retest (qa-tester)
| Check | Result |
|---|---|
| `./mvnw -B clean package` | 267 tests, 0 failures, 0 errors, 0 skipped; coverage gate met: instructions 99.80%, branches 100% (156/156), lines 99.57%, methods 99.42% |
| Full suite repeated | 3 more `./mvnw -B test` runs: 267/267 each. No flaky test. |
| Timing-sensitive classes (`CatalogueEndToEndTest`, `CatalogueApiAdapterConcurrencyTest`, `CatalogueApiAdapterTest`, 47 tests) | 5 runs each at default, `-XX:ActiveProcessorCount=1` and `=2`: 15/15 green. `-DargLine` replaces JaCoCo's agent, so the CPU-limited runs used `-Djacoco.skip=true`. |
| Doclint (`javadoc -package -Xdoclint:all`, main) | Exactly the 5 accepted "default constructor" warnings (subtask 29), nothing else |
| Live smoke (jar on port 8089, live API) | All 4 answers match README §4; unknown user 404, missing `set` 400, `threshold=1.5` 400, all `ProblemDetail`. Cold call 3.7 s, warm 0.03 s. No ERROR/WARN in the log. |

QA score: **10**.

## Review (code-reviewer)
Score **9.3**: no correctness defects in the code; three documentation must-fixes.

| # | Finding | Severity | Fix |
|---|---|---|---|
| 1 | Coverage figures stale in the project doc and FINAL-AUDIT (99.2 / 99.4 / 98.7 / 99.4, "statements") | must-fix | Both now give the JaCoCo figures in its own names: instructions 99.8, branches 100, lines 99.6, methods 99.4 |
| 2 | FINAL-AUDIT Javadoc row said 36 files, 0 warnings | must-fix | 37 files, 5 accepted default-constructor warnings |
| 3 | FINAL-AUDIT header, "combines" line, branch note and summary table stopped at 26/27 | must-fix | Covers 01–29 (no 22); rows 28 and 29; uncommitted note updated |
| 4 | `CatalogueApiAdapterConcurrencyTest.awaitBlocked` trusted the thread state alone: a thread parked earlier (class loading, logging) could pass, making the "waiter" tests flaky or vacuous | should-fix | It now also requires a `CatalogueApiAdapter.await` frame on the thread's stack (and drops `BLOCKED`, which `Future.get` never shows). Defect check: with `await` renamed, all 4 tests that use the helper fail ("never waited in CatalogueApiAdapter.await"); restored and `cmp`-verified. 5 runs each at 1, 2 and 8 CPUs: 15/15 green. |
| 5 | `userById`, `setById`, `loadOnce` in `CatalogueApiAdapter` had no §2.2 prefix | should-fix | Renamed `getUser`, `getSet`, `getOrFetchOnce` (private; no behaviour change) |
| 6 | `getOrFetchOnce` Javadoc packed two behaviours into one `@throws RuntimeException` | should-fix | Split: `@throws RuntimeException` and a separate `@throws Error` |

Optional findings, recorded for the owner (not changed):
- 7. `CatalogueMapper` also catches `NullPointerException`, so a real mapper bug would become a 502 (deliberate since audit 26).
- 8. `GlobalExceptionHandler` returns any `IllegalArgumentException`'s message as a 400; there is no fixed-text catch-all 500 `ProblemDetail`.
- 9. `Combinations.count` reassigns its parameter `k`.
- 10. `CustomBuildService` loads every user before the threshold is validated (documented in audit 06): an invalid threshold costs the upstream calls on a cold cache.
- 11. `fetchInParallel` has no concurrency cap (fine for 11 users / 15 sets); only `by-id` details are cached, list and lookup endpoints are fetched per request.

## Gates after the fixes
| Gate | Result |
|---|---|
| `./mvnw -B clean package` | 267 tests, 0 failures, 0 errors; coverage gate met |
| `CatalogueApiAdapterConcurrencyTest` at 1, 2, 8 CPUs | 5 runs each, all green |

Average after fixes: (9.3 + 10) / 2 = **9.65**, and every must-fix and should-fix is fixed. Awaiting owner review.
