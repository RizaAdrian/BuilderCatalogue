# Audit 26: Bad catalogue data returns 502

- **Date:** 2026-12-08
- **Plan:** `.claude/plans/cache-and-error-fixes-plan.md` (subtask 26, plus the additions from the subtask 24 reviews)
- **Owner request:** "Map bad catalogue data to 502; today it returns 500 or 400". This is an owner-approved behaviour change (FINAL-AUDIT open decision 1, part).
- **Done by:** the main session: RED, GREEN and docs. Reviewed by fresh `code-reviewer` and `qa-tester` agents.

## Before
| Bad record | Exception | Response |
|---|---|---|
| Colour that is not a number, or missing | `IllegalStateException` (mapper) | **500**, Spring's default (not a `ProblemDetail` from our handler) |
| Negative count, blank piece id or design id | `IllegalArgumentException` (domain) | **400**, with the domain message as the detail. This is wrong (not the client's fault), and it leaked the piece id. |
| Set piece without a `part` | `NullPointerException` (mapper) | **500** |

## Change
| File | Change |
|---|---|
| `domain/exception/InvalidCatalogueDataException` (new) | `(kind, id, cause)`. The message names only the kind and id ("Invalid catalogue data for user u-id"), and the details stay in the cause. It lives in the domain, next to the not-found exceptions, so the web adapter can map it without depending on the API adapter (ArchUnit `adaptersAreIndependent`). |
| `adapter/out/catalogue/CatalogueMapper` | `toUser` and `toBrickSet` wrap `IllegalArgumentException`, `IllegalStateException` and `NullPointerException` thrown **inside the mapping only**, as the plan required. The fan-out and the HTTP calls are not wrapped. Javadoc `@throws` updated. |
| `adapter/in/web/GlobalExceptionHandler` | New handler: 502, fixed detail "The catalogue API returned invalid data". It logs the exception with its cause. The `IllegalArgumentException` → 400 handler stays, because what reaches it now comes from the request (e.g. `threshold`). Both "Known limitation (audit 08)" notes are removed. |
| `adapter/out/catalogue/CatalogueApiAdapter` | Class Javadoc names the new exception |

`NullPointerException` is included because a missing `part` is bad data too. Only the mapper's own code runs inside the `try`, so a programming bug elsewhere is not relabelled.

## TDD evidence
RED was run with the exception class in place but nothing throwing or handling it, so the tests compiled and failed on behaviour. **11 failures**, each for the expected reason:
- `CatalogueMapperTest`: 7, of which 2 were rewritten (now expect the new exception, naming the record, with the original as the cause) and 5 are new: negative count, blank piece id, negative set quantity, blank design id, missing part.
- `CatalogueControllerTest.invalidCatalogueDataIs502ProblemDetailWithoutDetails`: 400 instead of 502.
- `CatalogueApiAdapterConcurrencyTest.unmappableDetail…`: now expects the new exception.
- `CatalogueEndToEndTest`: `malformedColourFromCatalogueIsBadGateway` (500) and `negativeCountFromCatalogueIsBadGateway` (400). WireMock serves a valid summary and a bad detail for two new usernames.

Kept as a regression guard: the old `KnownLimitations.anyIllegalArgumentExceptionBecomes400` is now `InvalidInput.illegalArgumentExceptionFromAUseCaseIs400`, with the same assertion and new reasoning. `outOfRangeThresholdRejectedBelowIs400ProblemDetail` and the e2e `thresholdAboveOneIsBadRequest` are unchanged and green.

GREEN: the 88 tests in the affected classes plus ArchitectureTest pass.

## Deliberate defects (restored, `cmp`-verified)
| Defect | Caught by |
|---|---|
| m1: no `@ExceptionHandler` for the new exception (falls to 500) | web test + 2 e2e |
| m2: handler answers 400 | web test + 2 e2e |
| m3: handler leaks `e.getMessage()` (record id) | web test + 2 e2e |
| m4: user mapping doesn't catch `IllegalArgumentException` | 2 mapper tests + e2e negative count |
| m5: set mapping doesn't catch `NullPointerException` | `setPieceWithoutAPartIsInvalidCatalogueData` |
| m6: set failure labelled "user" | `negativeQuantityInASet…NamingTheSet` |

## Also fixed
`CatalogueEndToEndTest`'s class Javadoc still described the by-id calls "blocking inside `computeIfAbsent`", which subtask 25 removed. Subtask 25 missed it. It now just says WireMock answers on platform threads.

## Gates
| Gate | Before | After |
|---|---|---|
| `./mvnw -B clean package` | 256 tests | **264 tests**, 0 failures, coverage met (266 after review) |
| Coverage of the changed classes | | `CatalogueMapper`, `GlobalExceptionHandler` and `InvalidCatalogueDataException`: 100% instructions and branches |
| `src/main` diff | `CatalogueApiAdapter` (subtask 25) | plus `CatalogueMapper`, `GlobalExceptionHandler`, and the new exception |

## Docs
- README:
  - The error table has a new 502 row.
  - The test counts are 264: adapter 37, web 31, e2e 22.
  - The e2e row mentions invalid data.
- CLAUDE.md: the error-mapping sentence covers the new exception and that only `CatalogueMapper` throws it.
- The project doc says 264.
- FINAL-AUDIT:
  - The gate row and the total.
  - Row 26.
  - Open decision 1: its two items are struck through and marked resolved.

## Not in scope
Open decision 1's remaining items are not part of this request:
- validating the threshold before loading users, and the base URL at startup
- 504 for timeouts
- `spring.mvc.problemdetails.enabled`

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; exception placement and ArchUnit, catch scope incl. NPE accepted, no leaks, Javadoc, numbers) | 9.5 | 1: FINAL-AUDIT header still said 01–23 / "23 is uncommitted" |
| qa-tester (`clean package` 264; changed classes 100%; RED reproduced: exactly 11 failures; its defects caught except **removing `LOG.warn`**; **live jar on the real catalogue: all 4 answers unchanged**, unknown user 404, `threshold=1.5` 400) | 9.5 | 1: the project doc still said "20 end-to-end tests" |
| **Average** | **9.5**: approved | |

Fixes:
1. **(cr, must-fix)** FINAL-AUDIT now says subtasks 24–26 in its date, branch, combines, deviation and audits lines, that 23–26 are uncommitted, and that 25 and 26 were done by the main session.
2. **(qa, must-fix)** The project doc says 22 end-to-end tests.
3. **(qa)** The FINAL-AUDIT total was grouped oddly; it now gives the history (146 through 13, + 82, + 20 end-to-end, + 8, + 10).
4. **(qa)** The README's "logged" claim wasn't tested. New `invalidCatalogueDataIsLoggedWithTheRecordAndCause` (Spring Boot `OutputCaptureExtension`) checks that the log carries the record and the cause. Defect n1 (no `LOG.warn`) is now **caught**.
5. **(qa)** The user-side `NullPointerException` wasn't tested. New `missingVariantInAnInventoryIsInvalidCatalogueData`. Defect n2 (user catch without NPE) is now **caught**.
6. **(cr, optional)** A null `dto` would throw from inside the catch. Left as is: the client never passes null.

After the fixes: **266 tests**, and 8 of 8 defects caught (m1–m6, n1, n2).
