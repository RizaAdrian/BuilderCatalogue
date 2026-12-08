# Audit 11 — Requirements Verification

**Date:** 2026-12-08
**Scope:** Check that the application answers every in-scope question in `README.md` correctly. Verification only; no production or test code was changed.

## Method

1. Read `README.md` and the implementation (domain, application, both adapters, config).
2. Ran the quality gates: `./mvnw package`.
3. Ran the jar against the live catalogue API and called every endpoint, including the error cases.
4. Downloaded the raw API data (11 users, 15 sets) with `curl` and recomputed every answer in a separate Python script. The script shares no code with the application and searches the custom-build question over every group size, not only k, which also tests the "the best group has exactly k users" argument.

## Quality gates

| Gate | Result |
|------|--------|
| compile | ✅ |
| test | ✅ 139 tests, 0 failures, 0 errors, 0 skipped |
| package + JaCoCo check | ✅ instructions 98.9%, branches 99.1%, lines 98.2% |

## Requirements

| # | Requirement | App answer | Independent check | Result |
|---|-------------|------------|-------------------|--------|
| Core | Sets **brickfan35** can build | car-wash, castaway, undersea-monster | Same 3 sets. Every other set is short by 224–1079 pieces | ✅ |
| Stretch 1 | Who **landscape-artist** can combine with for **tropical-island** | Cannot build alone. Missing 60 pieces. Smallest group: `[spaceman77]` | Same. spaceman77 is the only user who covers the gap alone. All 9 working pairs include spaceman77, so the minimal answer is complete | ✅ |
| Stretch 2 | Largest custom build for **megabuilder99** that ≥ 50% of the other users can complete | 423 pieces (109 distinct). 5 of 10 users can build it | Same total over every group size ≥ 5. The same 5 users can build it, and megabuilder99 owns it all | ✅ |
| Stretch 3 | dr_crocodile colour substitution | Not implemented | — | Out of scope (agreed in the plan) |

### Other checks

| Check | Result |
|-------|--------|
| Colour is a string in user data and a number in set data | Both are mapped to `int` (`CatalogueMapper`) ✅ |
| Unknown user or set (the API answers 403) | 404 `ProblemDetail` ✅ |
| Threshold outside (0, 1] | 400 `ProblemDetail` ✅ |
| Non-numeric threshold | 400 ✅ |
| Missing `set` parameter | 400 ✅ |

## Observations (no action taken; for the human reviewer to decide)

> Observations 1–3 were fixed in subtask 12 (see `12-error-response-fixes.md`).

1. **Inconsistent error format.** A missing `set` parameter returns Spring's default error JSON (`timestamp/status/error/path`), not a `ProblemDetail` like the other errors.
2. **Exception text sent to clients.** A non-numeric threshold returns `"detail":"For input string: \"abc\""`, the raw exception message.
3. **Upstream API failures** (5xx or a timeout) are not mapped and reach the client as a generic 500. A 502 or 503 would say more clearly that the catalogue API failed.
4. **README ambiguity.** "Largest collection" is measured by total piece count, which is the plan's documented choice. Measuring by distinct pieces could give a different answer.

## Verdict

All in-scope requirements are met, and the application's answers match the independent calculation exactly. Awaiting human review.
