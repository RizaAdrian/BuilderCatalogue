# Audit 07 — Outbound adapter (catalogue API)

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
1. Rename `CatalogueApiClient`'s `get*` methods to `fetch*` (CLAUDE.md §2.2: `fetch` for network calls).
2. Test the adapter against trimmed real JSON with `MockRestServiceServer`: string vs. number colours, 403 meaning "not found", and caching.
3. Complete the Javadoc for the adapter package.

## Pre-change quality gate
`./mvnw test` → ✅ exit 0.

## 1. Rename
- `getUsers`, `getUserByUsername`, `getUserById`, `getSets`, `getSetByName` and `getSetById` became `fetch…`.
- The 12 references are all inside `adapter/out/catalogue`. The class is package-private, so no other code is affected.
- The first attempt used `sed -E 's/\b…/'`. BSD `sed` on macOS doesn't support `\b`, so **nothing changed**. A grep afterwards caught it. It was redone with `perl -pi`, and no `get…` references remain.
- Full suite after the rename: 94/94 ✅ (no behaviour change).

## 2. Fixtures: `src/test/resources/catalogue/` (trimmed real API responses, fetched 2026-12-07)
| File | Content |
|---|---|
| `users.json`, `sets.json` | List responses, trimmed to 2 users and 1 set |
| `user-summary-brickfan35.json`, `set-summary-tropical-island.json` | Lookup responses, unmodified |
| `user-detail-brickfan35.json` | 2 designs × 2 colours. **Colours are strings** (`"155"`). |
| `set-detail-tropical-island.json` | 3 pieces. **Colours are numbers** (`152`). |
| `not-found.html` | The real 403 HTML body for an unknown name |

- Only list lengths were trimmed. `brickCount` and `totalPieces` keep their real values, so they no longer add up to the trimmed lists. The mapper ignores them.
- Raw downloads were kept in an isolated scratch folder, and the trimming script was run with `python3 -I`.

## Tests added
### `adapter/out/catalogue/CatalogueApiAdapterTest.java` (17 tests)
- `MockRestServiceServer` is bound to a `RestClient.Builder`, so the **real JSON conversion** the app uses is exercised. Expectations are unordered, because details are fetched in parallel.
- **Users:**
  - lookup → id → detail, with string colours parsed
  - 403 HTML and 404 both mean empty
  - other 4xx and 5xx errors on a lookup propagate
  - a 403 on a *detail* call propagates rather than being swallowed
  - `findAllUsers` keeps the API's order
  - a parallel failure surfaces the original exception, unwrapped
  - `{}` and an empty body both mean no users
- **Sets:** lookup → detail with number colours; 403 means empty; `findAllSets`; `{"Sets":null}` and an empty body both mean no sets.
- **Caching:** two `findAllUsers` calls plus a `findByUsername` fetch each user detail **once**; likewise for sets.
- **Stability:** the adapter tests were run 10 times in a row, 10/10 passed. `MockRestServiceServer` is hit from several virtual threads, so flakiness was a real risk.

### `adapter/out/catalogue/CatalogueMapperTest.java` (7 tests)
Colours with whitespace; non-numeric and missing colours (`IllegalStateException` naming the value and the user); null collections, variants and pieces; repeated pieces summed.

## Making up for the missing RED phase — including an incident
### Incident: mutations accumulated in the source files
- The first mutation run looped over `FILES="CatalogueApiClient CatalogueApiAdapter …"` with `for f in $FILES`.
- **zsh doesn't word-split unquoted variables**, so `cp` received one non-existent filename. **No backups were made and no restores happened.** All 9 mutations piled up in the source files, which made every result after O1 invalid.
- **Detected** from the `cp: … No such file or directory` lines and the final "NOT RESTORED" check.
- **Recovered:**
  - Each mutation was a single exact replacement, so a script undid them in reverse order (O9 → O1), asserting exactly one match each time.
  - It then verified that every original snippet was present exactly once and no mutant text remained.
  - All four files were then printed in full and compared line by line with the copies read at the start of the subtask: 67, 94, 47 and 58 lines, identical apart from the intended `fetch` rename.
  - The full suite passed: 116/116.
- **Redone safely:** a literal file list; backups counted before starting; a restore **and** `diff` after every mutation; `set -e` so the run stops at the first failure.
- **Earlier subtasks were not affected.** Subtasks 02–05 used one file variable per mutation, and 06 used a literal list. All of them checked restores with `diff`.
- **Prevention:** a memory note now records the zsh, BSD `sed` and glob behaviour for future sessions.

### Valid results (safe re-run, each mutation on its own)
| Defect | Caught? | Failing tests |
|---|---|---|
| O1: 403 no longer means not found | ✅ | 2 |
| O2: every client error swallowed | ✅ | 1 |
| O3: user cache bypassed | ✅ | 1 |
| O4: set cache bypassed | ✅ | 1 |
| O5: parallel exceptions not unwrapped | ✅ | 1 |
| O6: colour not trimmed | ✅ | 1 |
| O7: `designID` JSON name mapping removed | ✅ | 3 |
| O8: missing user list not handled | ✅ | 1 |
| O9: missing set list not handled | ✅ | 1 |

All four files were identical to their backups afterwards.

## Findings (documented, not changed, per CLAUDE.md §15.0.1)
1. **HTTP call inside `ConcurrentHashMap.computeIfAbsent`** (`userById` / `setById`).
   - The map locks a bin while the lambda runs, so other ids in that bin wait for the HTTP call.
   - On **Java 21** a virtual thread blocking under that lock pins its carrier thread. JEP 491 fixed this only in JDK 24. So "parallel" fetching can be capped near the CPU count.
   - It is correct and can't deadlock. The test data is too small to show the slowdown.
   - Possible fix: `get`, then fetch outside the map, then `putIfAbsent`. A rare duplicate fetch would be harmless.
   - Documented in the class Javadoc. **Needs your approval.**
2. **`Error` causes are wrapped.** In `await`, an `ExecutionException` whose cause is an `Error` (e.g. `OutOfMemoryError`) is wrapped in `IllegalStateException` instead of rethrown as-is. That's minor; rethrowing `Error` would be more conventional. Not tested, for the reason in the coverage notes below.
3. **The cache never expires.** Already documented. Acceptable for this exercise.

## Javadoc (CLAUDE.md §12.2)
- **Client:** constructor and all six `fetch*` methods, with `@throws` covering the 403/404 rule and noting that detail calls never swallow 403.
- **Adapter:**
  - class doc updated with finding 1 and the exceptions it throws
  - the package-private constructor and `create` (`@return`)
  - the `@Override` port methods inherit their docs from the ports
- **Mapper:** private constructor, `toUser` (`@throws`) and `toBrickSet`.
- **DTOs:** all 11 records have a description and `@param`s, including the JSON key quirks (`"Users"`, `"Sets"`, `"designID"`).
- `javadoc -package -Xdoclint:all` over all of domain, application and `adapter/out`, **unfiltered**: 0 warnings, 0 errors.
- **No logic was changed** apart from the approved rename.

## Post-change quality gates
| Gate | Result |
|---|---|
| `./mvnw clean package` (compile, test, package) | ✅ exit 0, 118 tests, 0 failures, jar built |

## Coverage
| Scope | Before | After |
|---|---|---|
| `CatalogueApiClient` | partial | **20/20 lines, 12/12 branches** |
| `CatalogueMapper` | 0 | **16/16 lines, 8/8 branches** |
| DTO records | 0 | 11/11 |
| `CatalogueApiAdapter` | partial | 23/27 lines, 1/2 branches |
| Project total, lines | 250/339 (73.7%) | **310/339 (91.4%)** |
| Project total, branches | 86/108 (79.6%) | **107/108 (99.1%)** |

Not covered in `CatalogueApiAdapter.await`:
- the `InterruptedException` path (3 lines)
- the non-`RuntimeException` cause path (1 line, 1 branch)

The fetch lambdas can't throw checked exceptions, so only an `Error` could reach the second path. Testing either would need contrived thread-interrupt or `Error` injection. Accepted.

## Open decisions for the project owner
- Finding 1 (this audit): move the HTTP call out of `computeIfAbsent`?
- Audit 06: validate the threshold early?
- Audit 05: clamp vanishingly small thresholds to at least 1 user?
- Audit 04: fix `Combinations.count` early saturation?

## Notes
- No commits made.

## Files changed
- `src/main/java/org/work/buildercatalogue/adapter/out/catalogue/CatalogueApiClient.java` (rename and Javadoc)
- `src/main/java/org/work/buildercatalogue/adapter/out/catalogue/CatalogueApiAdapter.java` (rename of calls and Javadoc)
- `src/main/java/org/work/buildercatalogue/adapter/out/catalogue/CatalogueMapper.java` (Javadoc only)
- `src/main/java/org/work/buildercatalogue/adapter/out/catalogue/CatalogueApiDtos.java` (Javadoc only)
- `src/test/java/org/work/buildercatalogue/adapter/out/catalogue/CatalogueApiAdapterTest.java` (new)
- `src/test/java/org/work/buildercatalogue/adapter/out/catalogue/CatalogueMapperTest.java` (new)
- `src/test/resources/catalogue/*` (7 new fixtures)
- `.claude/tasks/subtasks.md` (status)
