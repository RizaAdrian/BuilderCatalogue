# Status bookkeeping, cache lock, bad-data 502, full review: plan

## Context
Owner request (2026-12-08, after subtask 23):
> fix step 4 and Move the HTTP fetch out of the cache lock. The E2E tests showed it limits parallel fetching and Map bad catalogue data to 502; today it returns 500 or 400. Then do a full review of the requirements and tests

## Subtasks
| # | Subtask | Acceptance criteria |
|---|---|---|
| 24 | Status bookkeeping | Root `/docs/` in `.gitignore`. `subtasks.md` rows 10–13 marked reviewed (the owner approved them before work continued; FINAL-AUDIT deviation 3). |
| 25 | HTTP fetch out of the cache lock | **Behaviour change, owner-approved** (FINAL-AUDIT open decision 2). `CatalogueApiAdapter` caches by id, but no network call runs inside `ConcurrentHashMap.computeIfAbsent`. Strict TDD. See the design below. |
| 26 | Bad catalogue data → 502 | **Behaviour change, owner-approved** (open decision 1, part). A malformed colour (today 500) and a value the domain rejects while mapping catalogue data, e.g. a negative count (today 400), both return 502 `ProblemDetail` with a fixed message and no exception text. Bad **client** input (e.g. `threshold=1.5`) stays 400. Strict TDD. |
| 27 | Full review of requirements and tests | Every README requirement and every point of the recruiter notes traced to code, tests and docs. Live answers re-checked against independent scripts. Test-suite review for gaps and weak tests. Findings fixed or recorded. Audit `27-…`. |

Each subtask: gates before and after, an audit file, reviewer scoring (avg ≥ 9.5), human review.

## Subtask 25 design: fetch outside the lock
- **Today:** `usersById.computeIfAbsent(id, key -> map(client.fetch(key)))`. The HTTP call runs while the map bin is locked. On Java 21 that pins the virtual thread to its carrier, so the parallel fan-out runs about one fetch per CPU at a time (seen in subtask 21).
- **Change:** cache a `CompletableFuture` per id instead. `computeIfAbsent` only creates the future, which is cheap and holds the lock briefly. The fetch runs in the future, outside the lock.
  - Concurrent callers for the same id share one future, so each id is still fetched once.
  - A failed future is removed from the map, so failures are not cached. That is today's behaviour.
- **The RED test (adapter level):** with a fake HTTP layer that blocks every fetch until *N* fetches are in flight at the same time (N > number of carrier threads), the fan-out completes. With today's code the fetches are pinned, never reach N together, and the test fails on its timeout.
- **Other tests to keep:** each id is fetched once, also under concurrent requests; failures are not cached; existing exception types still propagate (a 403 on by-id, a `RestClientException` gives 502).
- **E2E:** the existing tests must stay green. The pinning note in docs and Javadoc is updated.

## Subtask 26 design: bad catalogue data → 502
- **New domain exception** `domain.exception.InvalidCatalogueDataException`. The web adapter may depend on the domain, and the adapters stay independent (ArchUnit).
- `CatalogueApiAdapter` (or the mapper) wraps any `IllegalStateException` or `IllegalArgumentException` raised while mapping a catalogue DTO into that exception, naming the record (user or set id) but not echoing raw data to the client.
- `GlobalExceptionHandler` maps it to **502** with a fixed detail, logs the cause, and leaks no exception text.
- **Tests first:**
  - mapper and adapter: malformed colour, negative count → the new exception
  - web: → 502 problem+json with the fixed detail
  - E2E (WireMock): a user whose detail has a malformed colour → 502
  - unchanged: `threshold=1.5` → 400 "threshold must be in (0, 1], was 1.5"

## Additions from the subtask 24 review (code-reviewer)
- **25:**
  - Make N = max(4, `availableProcessors()` + 2). A fixed N would pass on a big machine even with the bug.
  - Await on a `CountDownLatch` or `Phaser` with a timeout.
  - Remove failed futures with `remove(id, future)`, so a newer future is never removed. Test the retry after a failure.
  - Unwrap `CompletionException` and `ExecutionException` to the original exception types (404 on 403, 502 on `RestClientException`). Test interrupt handling.
  - Update CLAUDE.md "Caching and parallelism" and the class Javadoc.
- **26:**
  - Scope the try/catch to the mapper call only, never the fan-out or the whole adapter.
  - RED tests that client-input `IllegalArgumentException`s (`threshold=1.5`) and use-case-level ones still give 400.
- **25 (from round 2):**
  - Run the fetch on the adapter's existing virtual-thread executor, never the ForkJoin common pool. `supplyAsync` without an executor would cap parallelism near the CPU count, which is the limit this subtask removes.
  - A mapping failure (the subtask 26 exception) is removed from the map like any other failure.

## Subtask 28 (owner request 2026-12-08: "do a full review and retest all tests")
- **Code review:** `code-reviewer`, read-only, over the whole codebase (not just the diff): correctness, SOLID, hexagonal rules, naming, Javadoc, error handling, concurrency, test quality.
- **Retest:** `qa-tester`, the only Maven user:
  - `clean package`
  - the full suite repeated
  - the timing-sensitive classes repeated, including with 1 and 2 CPUs
  - Javadoc doclint
  - a live smoke run of the jar
- **Afterwards:** findings fixed (TDD for any code change) or recorded; audit `28-…`; FINAL-AUDIT closed out.
