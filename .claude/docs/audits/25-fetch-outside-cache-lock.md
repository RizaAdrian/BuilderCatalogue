# Audit 25: HTTP fetch moved out of the cache lock

- **Date:** 2026-12-08
- **Plan:** `.claude/plans/cache-and-error-fixes-plan.md` (subtask 25 design, plus the additions from the subtask 24 reviews)
- **Owner request:** "Move the HTTP fetch out of the cache lock. The E2E tests showed it limits parallel fetching". This is an owner-approved behaviour change (FINAL-AUDIT open decision 2).
- **Done by:** the main session: RED, GREEN and docs. Reviewed by fresh `code-reviewer` and `qa-tester` agents.

## Problem
`CatalogueApiAdapter` cached with `usersById.computeIfAbsent(id, key -> map(client.fetch(key)))`.
- **The lock:** `computeIfAbsent` holds the map bin's monitor while the mapping function runs, so the HTTP call ran under a lock.
- **Java 21 pinning:** a virtual thread that blocks while holding a monitor pins its carrier thread. The fan-out could therefore run only about one fetch per carrier (the CPU count) at a time.
- **Callers for the same id:** a second caller waited on the monitor, which is not interruptible. If the first caller's fetch failed, the second caller fetched again.

## Change (`src/main`: `CatalogueApiAdapter` only)
- The maps hold a `CompletableFuture<User>` or `CompletableFuture<BrickSet>` per id.
- The new `loadOnce(cache, id, fetch)` works like this:
  1. `putIfAbsent` an empty future. This is the only map write, and it doesn't call user code under the lock.
  2. If another caller's future is already there, wait for it with the existing `await`. That rethrows the original `RuntimeException`, or throws `IllegalStateException` on interrupt and keeps the interrupt flag.
  3. Otherwise fetch **on the calling thread** (in the fan-out, that is already a virtual thread), complete the future, and return.
  4. On any failure, `remove(id, mine)` first (two-argument, so only this future is removed), then `completeExceptionally`, then rethrow. Failures are not cached, as before.
- **Deviation from the plan, for the better:** the plan said to run the fetch "on the adapter's virtual-thread executor". Running it on the caller's own thread needs no executor at all. There is nothing to shut down and no common pool, and the fan-out still decides the parallelism. The review concern (no ForkJoin common pool) is met.
- **Unchanged:** the public API, exception types, cache lifetime (no expiry), and the fan-out with its `await`.

## TDD evidence
New class `CatalogueApiAdapterConcurrencyTest` (6 tests; 8 after review round 1, of which 4 fail on the old code, the 4th being the `Error` test). Its fake `ClientHttpRequestFactory` routes by path, counts requests, and can hold a detail fetch open until the test releases it.

| Test | On the old code (RED) | Reason |
|---|---|---|
| `detailFetchesOverlapBeyondTheNumberOfCarrierThreads` (N = max(4, CPUs + 2) = 10 here; 5 s latch timeout) | **FAIL**: "all 10 detail fetches were in flight at the same time" was false | Pinning: 8 carriers were blocked under the monitor, so fetches 9 and 10 never started |
| `interruptedWaiterFailsButTheSharedFetchCompletes` | **FAIL**: the waiter didn't fail | The waiter was BLOCKED on the monitor, which ignores interrupts |
| `waiterOfAFailedFetchGetsTheOriginalException` | **FAIL**: 2 detail requests, expected 1 | After the first fetch failed, the waiter fetched again |
| `concurrentCallersForOneIdShareOneFetch` | pass (regression guard) | `computeIfAbsent` also fetched once |
| `failedFetchIsNotCachedSoTheNextCallRetries` | pass (guard) | |
| `unmappableDetailIsNotCachedSoTheNextCallRetries` | pass (guard) | Covers mapping failures, which subtask 26 changes |

GREEN: all 6 pass (all 8 after round 1), along with the 17 existing `CatalogueApiAdapterTest` tests. The class runs in about 0.06 s, and it was green 3 times in a row.

## Deliberate defects in the new code (restored, `cmp`-verified)
| Defect | Caught by |
|---|---|
| g: failed future stays cached (no `remove`) | 2 tests: both "not cached" tests |
| h: waiter doesn't unwrap `ExecutionException` | 2 tests: `waiterOfAFailedFetch…` and the existing `failingDetailFetchInParallel…` |
| i: interrupt flag not restored | `interruptedWaiterFails…` |
| j: no sharing (a waiter fetches again) | 6 tests, including both caching tests |
| l (round 1): `catch (RuntimeException)` instead of `Throwable` | `errorFromAFetchReachesTheWaiterAndIsNotCached` |
| d2 (round 1): set path bypasses `loadOnce` | `failedSetFetchIsNotCached…`, `eachSetDetailIsFetchedOnceAcrossCalls` |
| k: `remove` after `completeExceptionally` | **Survived.** The order matters only if a third caller arrives in the window between the two statements, and then it gets the stale failure rather than retrying. No deterministic test can hit that window. The code comment explains the order. |

## Gates
| Gate | Before | After |
|---|---|---|
| `./mvnw -B clean package` | 248 tests, coverage met | **254 tests**, 0 failures, coverage met |
| `src/main` diff | none | `CatalogueApiAdapter.java` only |

## Docs
- README: §3 and §7 say 254 (256 after review round 1), and the adapter row is 30 (32 after round 1) with the concurrency tests described.
- The project doc says 254.
- CLAUDE.md: the "Caching and parallelism" paragraph describes the future-per-id cache and warns never to put the HTTP call back in `computeIfAbsent`.
- FINAL-AUDIT: the gate row, the total (146 + 82 + 20 + 6), row 25, and open decision 2 marked resolved.
- The adapter's class Javadoc replaces the "Known limitation (audit 07)" paragraph.

## Known gaps
- Defect k above (race-only).
- The end-to-end tests don't measure parallelism. WireMock serves requests on platform threads, so they never showed the pinning directly. The unit test above does.

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; `loadOnce` under concurrency, `Throwable` rethrow, caller-thread fetch judged better than the plan's executor, defect k reasoning accepted, docs and numbers) | 9.5 | none |
| qa-tester (`clean package` 254; concurrency class 10/10 runs, and green with `-XX:ActiveProcessorCount=2` and `=1`; RED reproduced: exactly the 3 claimed failures; its defect A (no `complete`) caught; **its defect B, `catch (Exception)`, survived**) | 9.4 | none |
| **Average** | **9.45**: below 9.5, so every point was fixed and fresh reviewers score again | |

Fixes:
| # | Issue (reviewer) | Fix |
|---|---|---|
| 1 | No test for an `Error` from a fetch. With the catch narrowed to `Exception`, the future would never complete and later callers would hang (qa) | `errorFromAFetchReachesTheWaiterAndIsNotCached`: the owner gets the `Error`, the waiter gets `IllegalStateException` caused by it, and a third call retries and succeeds. Defect l (`catch (RuntimeException)`) re-run: **caught**. This also covers `await`'s wrapping branch, so `CatalogueApiAdapter` is now 100% instructions and branches. |
| 2 | The set cache wasn't exercised (qa) | `failedSetFetchIsNotCachedSoTheNextCallRetries` (`findByName` fails, then `findAllSets` twice: 2 detail requests). A set path without `loadOnce` (defect d2) is caught by it and the existing caching test. |
| 3 | `awaitBlocked` accepted a park anywhere, so release could come before the waiter reached the cache (cr) | It now also waits until the second caller's username lookup is done (2 by-username requests), so the park is the wait on the shared future |
| 4 | `Caller.run` caught only `RuntimeException`; an `Error` would surface as an NPE (cr) | Catches `RuntimeException \| Error` |
| 5 | The overlap test's RED depends on Java 21 (cr) | Javadoc notes JEP 491 (Java 24+) |
| 6 | Naming of `userById`/`setById` (cr, optional, "not worth changing") | Left: private cache getters |

After the fixes:
- `./mvnw -B clean package` gives **256 tests** (254 + 2), 0 failures, and coverage met.
- `CatalogueApiAdapter`: 200/200 instructions and 4/4 branches.
- No line over 120 characters.
- Defects: 6 of 7 caught (g, h, i, j, l, d2). The race-only k survives, as before.

## Team review: round 2 (fresh reviewers)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; all round-1 fixes verified; `loadOnce` correct; no flake window; numbers agree) | 9.6 | none |
| qa-tester (`clean package` 256, `CatalogueApiAdapter` 100% (200/200 instructions, 4/4 branches); 10/10 runs plus runs with 1 and 2 CPUs; old code → 4 failures (the 3 RED + the `Error` test); `catch (RuntimeException)` now caught; its own defects (no `complete`, no `remove`) caught) | 9.7 | none |
| **Average** | **9.65**: approved | |

Optional points applied afterwards:
- The audit counts now say 8 tests and 4 RED, and the defect table includes l and d2.
- FINAL-AUDIT row 25 is updated to match.
- The `loadOnce` Javadoc says how an `Error` is rethrown.
- The test has a `holdFetches(DetailAnswer)` overload instead of wrapping twice.

Left as is: a `complete`-less defect is detected only via `@Timeout(30)` (about 90 s). That is acceptable for a defect run.
