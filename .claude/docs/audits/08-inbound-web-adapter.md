# Audit 08 — Inbound web adapter

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
- MockMvc tests for the three REST endpoints: JSON shape, 404 for an unknown user or set, and 400 for a bad threshold.
- Complete the Javadoc for `adapter/in/web`.

## Pre-change quality gate
`./mvnw test` → ✅ exit 0.

## Test design
- `MockMvcBuilders.standaloneSetup` with the **real** `CatalogueController` and `GlobalExceptionHandler`. It is plain spring-test, so no new dependency.
- Each inbound port has a single method, so every use-case stub is a lambda. No Mockito.
- Trade-off: standalone MockMvc uses Spring MVC's default JSON converter rather than Spring Boot's auto-configured one. The real configuration is exercised end to end in subtask 10.

## Tests added: `adapter/in/web/CatalogueControllerTest.java` (13 tests)
| Endpoint | Tests |
|---|---|
| `buildable-sets` | Full JSON shape (`username`, `count`, `sets[].name/setNumber/totalPieces`); empty result gives 200 with `[]`; unknown user gives **404 `application/problem+json`** with its detail |
| `collaborators` | Full JSON shape with `missingPieces` **sorted** and `missingPieceCount` = total units; the `set` query parameter is passed through; unknown set gives 404; missing `set` gives 400 |
| `custom-build` | Full JSON shape (`totalPieces` = units, `distinctPieces` = entries, sorted pieces); **threshold defaults to 0.5**; non-numeric threshold gives 400; out-of-range threshold from the layer below gives 400 problem+json |
| Known limitations (pinned) | Any `IllegalArgumentException` gives 400; an upstream `HttpServerErrorException` is not mapped |

## Making up for the missing RED phase (deviation from CLAUDE.md §15.0)
Done with the safe procedure from subtask 07:
- a literal file list
- 3 backups, counted before starting
- a restore **and** `diff` after every mutation
- `set -e`

All three files were identical to their backups afterwards.

| Defect | Caught? | Failing tests |
|---|---|---|
| W1: username not echoed | ✅ | 1 |
| W2: count off by one | ✅ | 2 |
| W3: threshold default changed to 0.4 | ✅ | 1 |
| W4: `set` query parameter renamed | ✅ | 3 |
| W5: not-found mapped to 500 | ✅ | 2 |
| W6: bad request mapped to 500 | ✅ | 3. This revealed finding 1(b). |
| W7: colour and quantity swapped | ✅ | 1 |
| W8: `totalPieces` counts distinct pieces | ✅ | 1 |
| W9: `missingPieceCount` counts distinct pieces | ✅ | 1 |

## Findings (documented, not changed, per CLAUDE.md §15.0.1)
1. **The `IllegalArgumentException` → 400 mapping is too broad.**
   - (a) It catches every IAE thrown below the controller, not only bad request input. Bad upstream data, such as a blank `designID` that makes `Piece` throw, would come back as **400** (blaming the client) with an internal message. It should be 500 or 502.
   - (b) W6 showed that `?threshold=half` is handled by **this** handler too. Spring's `@ExceptionHandler` also matches on causes, and the `MethodArgumentTypeMismatchException` is caused by a `NumberFormatException`, which is an IAE.
   - A probe confirmed the response: `400 {"detail":"For input string: \"half\"", …}`. It's the right status, but the message doesn't name the parameter.
   - Pinned by `anyIllegalArgumentExceptionBecomes400`.
   - Possible fix: use Jakarta Bean Validation on the threshold (`@DecimalMin("0", inclusive=false)`, `@DecimalMax("1")`), which also resolves audit 06's finding. Add a `MethodArgumentTypeMismatchException` handler with a clear message, and narrow or remove the IAE handler.
2. **Upstream API failures are unmapped.** A `RestClientException` (API down, a 5xx, a timeout) falls through to Spring's default 500. 502 Bad Gateway or 503 would be more accurate, with a problem detail that doesn't leak upstream internals. Pinned by `upstreamApiFailureIsNotMapped`.

## Javadoc (CLAUDE.md §12.2)
- **Controller:** class (the error contract), constructor, and each endpoint with its **HTTP contract** (path, parameters, and the 200/400/404 meanings).
- **`GlobalExceptionHandler`:** class doc covers RFC 9457 and the known limitations; both handler methods are documented. Doclint flagged the implicit default constructor, so an explicit, documented one was added. That's the same pattern as `BuildabilityCalculator` in subtask 03, and the only non-comment change.
- **`CatalogueResponses`:** every record field and every `from` method. These records are the public JSON contract.
- `javadoc -package -Xdoclint:all` over domain, application and **both** adapters, unfiltered: **0 warnings, 0 errors**. `config` and the main class are left for subtask 09.

## Post-change quality gates
| Gate | Result |
|---|---|
| `./mvnw clean package` (compile, test, package) | ✅ exit 0, 131 tests, 0 failures, jar built |

## Coverage
| Scope | Before | After |
|---|---|---|
| `adapter.in.web` (7 classes) | 6/29 lines (via `contextLoads`) | **30/30 (100%)** |
| Project total, lines | 310/339 (91.4%) | **334/340 (98.2%)** |
| Project total, branches | 107/108 (99.1%) | 107/108 (99.1%) |

The line total grew by 1 because of the explicit handler constructor. What's still uncovered:
- `CatalogueApiAdapter.await` error paths (4 lines, accepted in audit 07)
- `BuilderCatalogueApplication.main`

## Open decisions for the project owner
1. **This audit:** narrow the 400 mapping, add Bean Validation for the threshold (also resolves audit 06), and map upstream failures to 502/503?
2. **Audit 07:** move the HTTP call out of `computeIfAbsent`?
3. **Audit 06:** validate the threshold early? Merged into item 1 if Bean Validation is chosen.
4. **Audit 05:** clamp vanishingly small thresholds to at least 1 user?
5. **Audit 04:** fix `Combinations.count` early saturation?

## Notes
- The probe used to check the 400 body was compiled and run from the scratchpad. Nothing was added to the project.
- No commits made.

## Files changed
- `src/main/java/org/work/buildercatalogue/adapter/in/web/CatalogueController.java` (Javadoc only)
- `src/main/java/org/work/buildercatalogue/adapter/in/web/CatalogueResponses.java` (Javadoc only)
- `src/main/java/org/work/buildercatalogue/adapter/in/web/GlobalExceptionHandler.java` (Javadoc plus an explicit no-argument constructor)
- `src/test/java/org/work/buildercatalogue/adapter/in/web/CatalogueControllerTest.java` (new)
- `.claude/tasks/subtasks.md` (status)
