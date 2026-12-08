# Audit 12 — Error Response Fixes

**Date:** 2026-12-08
**Scope:** Fix observations 1, 2 and 3 from audit 11. The project owner approved the behaviour change.
**Files changed:**
- `src/main/java/org/work/buildercatalogue/adapter/in/web/GlobalExceptionHandler.java`
- `src/test/java/org/work/buildercatalogue/adapter/in/web/CatalogueControllerTest.java`

## Behaviour change

| Case | Before | After |
|------|--------|-------|
| Missing `set` parameter | 400, Spring's default error JSON (`timestamp/error/path`) | 400 `ProblemDetail`, detail `Required query parameter 'set' is missing` |
| Non-numeric `threshold` | 400 `ProblemDetail`, detail `For input string: "abc"` | 400 `ProblemDetail`, detail `Invalid value for parameter 'threshold'` |
| Catalogue API error status, timeout or unreachable host | 500, Spring's default error | 502 `ProblemDetail`, detail `The catalogue API is unavailable`, error logged at WARN |

Not changed: 404 for an unknown user or set, 400 for an out-of-range threshold, and the general `IllegalArgumentException` → 400 mapping (still a known limitation from audit 08).

## TDD evidence

| Test | RED failure | GREEN |
|------|-------------|-------|
| `Collaborators.missingSetParameterIs400ProblemDetail` (replaces `missingSetParameterIs400`) | `Content type not set` | ✅ |
| `CustomBuild.nonNumericThresholdIs400ProblemDetailWithoutExceptionText` (replaces `nonNumericThresholdIs400`) | `expected:<Invalid value for parameter 'threshold'> but was:<For input string: "half">` | ✅ |
| `UpstreamFailures.catalogueServerErrorIs502ProblemDetail` | `HttpServerErrorException: 500 upstream stack trace` was not handled | ✅ |
| `UpstreamFailures.catalogueTimeoutIs502ProblemDetail` | `ResourceAccessException: Read timed out` was not handled | ✅ |

**Refactor step:** added `LOG.warn(...)` to the 502 handler. Before this change Spring logged upstream failures as a 500, so the log line keeps them visible.

**Existing tests changed (approved behaviour change):**
- `KnownLimitations.upstreamApiFailureIsNotMapped` was removed. It pinned the old 500 behaviour; the `UpstreamFailures` tests replace it.
- The two 400 tests were made stricter and renamed. Their status assertions are unchanged.

## Quality gates

| Gate | Before | After |
|------|--------|-------|
| compile | ✅ | ✅ |
| test | ✅ 139 tests | ✅ 140 tests (−1 removed, +2 added; 2 made stricter) |
| package + JaCoCo check | ✅ | ✅ |
| coverage | instructions 98.9%, branches 99.1%, lines 98.2% | instructions 98.9%, branches 99.1%, lines 98.3%. `GlobalExceptionHandler`: 100% |

## Running-server check

| Request | Response |
|---------|----------|
| `GET /api/users/brickfan35/collaborators` | 400 `Required query parameter 'set' is missing` |
| `GET /api/users/brickfan35/custom-build?threshold=abc` | 400 `Invalid value for parameter 'threshold'` |
| `GET /api/users/nobody/buildable-sets` | 404, unchanged |
| `GET /api/users/brickfan35/buildable-sets` (live API) | 200, the same 3 sets, unchanged |
| Same, with `catalogue.api.base-url=http://127.0.0.1:9` (unreachable) | 502 `The catalogue API is unavailable`, 1 WARN log line |

## Open points

- All upstream failures are mapped to 502, including timeouts. Splitting out 504 for timeouts is possible but was not requested.
- Bad upstream data that raises `IllegalStateException` in `CatalogueMapper` still becomes a 500. It was out of scope (not one of observations 1–3).

## Review round 1

| Reviewer | Score |
|----------|-------|
| `code-reviewer` | 9.6 (approved) |
| `qa-tester` | 9.0 |
| **Average** | **9.3**, below the 9.5 bar (CLAUDE.md §15.4) |

No bugs were found. The project owner chose to apply fixes A, B, C, D, F and G. E (a test for the WARN log) is not applied, by choice. 504 for timeouts remains an open decision.

| # | Fix | Change |
|---|-----|--------|
| A | The 502 body must not leak upstream text | `UpstreamFailures.catalogueFailureResponseDoesNotLeakUpstreamText` |
| B | An upstream 4xx other than 403/404 becomes 502, not passed on | `UpstreamFailures.catalogueClientErrorStatusIs502NotForwarded`, parameterised over 400, 401 and 429 |
| C | 502 on the collaborators endpoint | `UpstreamFailures.collaboratorsEndpointMapsCatalogueFailureTo502` |
| D | Generic `RestClientException` (e.g. a conversion failure) | `UpstreamFailures.genericCatalogueClientFailureIs502` |
| F | Javadoc of `handleBadRequest` names its known limitation | `GlobalExceptionHandler` |
| G | Test imports sorted | `CatalogueControllerTest` |

**Proof the new tests can fail.** They cover behaviour that already exists, so they passed at once. Two deliberate defects were applied one at a time, from a backup, and the file was restored and checked byte for byte with `cmp`:

| Deliberate defect | Tests that failed |
|-------------------|-------------------|
| M1: the 502 detail returns `e.getMessage()` | 8: A, B ×3, C, D and the 2 earlier upstream tests |
| M2: the handler catches only `HttpServerErrorException` and `ResourceAccessException` | 4: B ×3, D (the gaps these tests were added for) |

**Gates after round 1:** compile ✅. test ✅ 146 tests (140 + 6 runs: A, B ×3, C, D). package and the JaCoCo check ✅. Instructions 98.9%, branches 99.1%, lines 98.3%.

## Review round 2

| Reviewer | Score |
|----------|-------|
| `code-reviewer` | 9.7 (approved) |
| `qa-tester` | 9.5. Its own run of the gates: 146 tests green, JaCoCo check passes, `GlobalExceptionHandler` 100% |
| **Average** | **9.6**, which meets the 9.5 bar (CLAUDE.md §15.4) |

Both reviewers confirmed that A, B, C, D, F and G are present and correct, and that the fixes introduced nothing new. No bugs were found.

Remaining minor points (non-blocking, left to the project owner):
1. Both reviewers: the 4xx test (B) does not assert that its upstream text ("upstream said no") is absent from the body. Test A covers this only for 5xx. It would be a one-line addition.
2. `code-reviewer`: test A and `catalogueServerErrorIs502ProblemDetail` share their setup and could be merged. Keeping them separate is defensible: one behaviour per test.
3. `qa-tester`: 403/404 → not found is pinned in `CatalogueApiAdapterTest`, not in this subtask's tests. This is by design.

**Status:** team review approved (9.6). Awaiting human review.
