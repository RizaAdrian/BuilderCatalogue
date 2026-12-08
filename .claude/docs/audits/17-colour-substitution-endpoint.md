# Audit 17 — Colour-substitution web endpoint

**Date:** 2026-12-08
**Scope:** `GET /api/users/{username}/colour-substitutions` via a NEW `ColourSubstitutionController` and three additive response records. `CatalogueController` is untouched (its Javadoc says "one endpoint per README question", not "every endpoint", so it stays as is). No wiring change: the controller is a `@RestController` found by component scan, like `CatalogueController`, and its only dependency, `FindColourSubstitutionsUseCase`, is already a bean (audit 16).

**Files changed:**
- `src/main/java/org/work/buildercatalogue/adapter/in/web/ColourSubstitutionController.java` (new, package-private)
- `src/main/java/org/work/buildercatalogue/adapter/in/web/CatalogueResponses.java` (additive: `ColourChangeResponse`, `SubstitutableSetResponse`, `ColourSubstitutionsResponse`, one import)
- `src/test/java/org/work/buildercatalogue/adapter/in/web/ColourSubstitutionControllerTest.java` (9 tests, written by `qa-tester`, not edited here)
- `.claude/tasks/subtasks.md` (status)

## API

- Response: `{username, count, sets:[{name, setNumber, totalPieces, substitutions:[{from, to}]}]}`.
- `substitutions` is built from `ColourSubstitution.changes()`, so kept colours are absent and the order is by `from`.
- Sets keep the use case's order (sorted by name). 404 and 502 come from the existing `GlobalExceptionHandler`.
- The web adapter imports only an inbound port; `ArchitectureTest` is unchanged and green.

## TDD evidence

| Phase | Evidence |
|-------|----------|
| RED (`qa-tester`, verified by main session) | Test compilation failed only with `cannot find symbol` for `ColourSubstitutionController` |
| GREEN | Controller and records written; `ColourSubstitutionControllerTest`: 9 run, 0 failures |
| REFACTOR | Nothing to extract: the controller mirrors `buildableSets` and the records mirror `SetResponse` |

## Gates

| Gate | Before (audit 16) | After |
|------|-------------------|-------|
| `mvn -B clean package` | 217 tests, green | 226 tests, 0 failures, 0 errors, 0 skipped |
| JaCoCo check | met | "All coverage checks have been met" |
| Whole-project coverage | n/a | instructions 99.2%, branches 99.4%, lines 98.7%, methods 99.4% |
| New code | | `ColourSubstitutionController` 23/23 instructions, 7 methods; `SubstitutableSetResponse` 50/50; `ColourChangeResponse` 9/9; `ColourSubstitutionsResponse` 12/12; 0 missed, 0 branches |

`./mvnw` is broken (`.mvn/wrapper` missing), so Homebrew `mvn` was used.

## Deliberate defects (restored and `cmp`-verified after each)

| Defect | Caught by |
|--------|-----------|
| (a) map from `scheme()` instead of `changes()` | `keptColoursAreAbsentFromSubstitutions` (length 2, not 1), `returnsTheSetsWithCountAndPieceTotals` (first `from` is 6, not 7) |
| (b) reverse the substitutions order | `substitutionsAreSortedByFromColour` (first `from` is 24, not 5) |
| (c) pass a constant username to the use case | `passesTheUsernamePathVariableToTheUseCase`, `unknownUserIs404ProblemDetail` (detail says "fixed") |

## Smoke check (packaged jar, live catalogue API, port 8091)

```
GET /api/users/dr_crocodile/colour-substitutions
{"username":"dr_crocodile","count":1,"sets":[{"name":"coffee-bar","setNumber":"625XX","totalPieces":450,"substitutions":[{"from":1,"to":2},{"from":2,"to":9},{"from":4,"to":1},{"from":8,"to":5}]}]}
GET /api/users/nobody-xyz/colour-substitutions  ->  404
```

Matches expectations: coffee-bar only, four substitutions, the jar started, so the Spring context is fine. The jar was stopped afterwards.

## Deviations and open questions

- No deviation from the plan. The endpoint relies on the existing `GlobalExceptionHandler`. `ColourSubstitutionControllerTest` checks both 502 paths (a server error and a generic client failure). The handler's other upstream cases (timeout, 4xx statuses) are already covered in `CatalogueControllerTest` from earlier subtasks.
- Open: the README, `CLAUDE.md` and the project doc don't list the new endpoint yet. That is planned for subtask 18.

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer | 9.5 | none |
| qa-tester | 9.0 | none |
| **Average** | **9.25**: below 9.5, so every issue was fixed and fresh reviewers score again | |

Fixes:
| # | Issue (reviewer) | Fix |
|---|---|---|
| 1 | The sorted-order test checked only `from`, so sorting keys and values separately would pass (qa) | Now checks length 3 and every pair (5→24, 7→6, 24→5). Mutation (sorted keys paired with sorted values) now fails it. |
| 2 | The happy path checked only `substitutions[0]` (qa) | Covered by fix 1 plus `keptColoursAreAbsentFromSubstitutions` (list length 1) |
| 3 | No test for a scheme with no changes (qa) | `setWithAnIdentitySchemeAppearsWithEmptySubstitutions`: the set appears with `substitutions: []` |
| 4 | The generic 502 test didn't check for leaked upstream text (qa) | Now asserts the exception text is absent from the body |
| 5 | Route registration not checked through the Spring context (qa) | `colourSubstitutionsRouteIsRegistered` (in `BuilderCatalogueApplicationTests`) checks the `RequestMappingHandlerMapping`. Mutation (remove `@RestController`) fails it. |
| 6 | The "Deviations" sentence was unclear (cr) | Rewritten |
| 7 | README, `CLAUDE.md` and the project doc don't list the endpoint (cr) | Scheduled in subtask 18 and noted under "Deviations and open questions" |

Notes kept as they are (cr 2–3): the sorted test mostly exercises the domain's `TreeMap`, but it guards the response contract. `from`/`to` are colour ids without names, consistent with `PieceResponse`.

After fixes: the main session re-ran `mvn -B clean package`: **228 tests** (226 + 2), 0 failures, coverage check met. `src/main` is unchanged since round 1 (mutations restored and confirmed with `cmp`).

## Team review: round 2 (fresh reviewers, CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; confirmed all 7 round-1 fixes in the code) | 9.6 | none |
| qa-tester (the only Maven run: `mvn -B clean package`, 228 tests, coverage met, new classes 100%) | 9.6 | none |
| **Average** | **9.6**: approved | |

**Test count after round 1:** `ColourSubstitutionControllerTest` has **10** tests: 9 from RED plus the identity-scheme test. `BuilderCatalogueApplicationTests` gained the route test. Totals: 226 → **228**. Where earlier sections of this audit say 9 tests or 226, they describe the state before round 1.

Optional findings, left for the owner:
1. In the route test, `RequestMethod.GET` is fully qualified inline instead of imported. (cr, qa)
2. `useCase` in the controller test is a mutable field that tests reassign. It is safe because JUnit creates one instance per test. (cr)
3. The sorted-order test mostly exercises the domain's `TreeMap`, but it still guards the response contract. (qa)
4. The 502 mapping for timeouts and 4xx is covered only in `CatalogueControllerTest`. (qa)
5. Outside this subtask: `./mvnw` is broken because `.mvn/wrapper` is missing. (qa)
