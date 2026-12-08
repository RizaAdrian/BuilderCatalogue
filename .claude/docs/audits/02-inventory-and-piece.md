# Audit 02 — `Inventory` and `Piece`

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
Add unit tests for the existing `Inventory` and `Piece` domain classes, and complete their Javadoc (CLAUDE.md §12.2). Acceptance criterion: `domain.model` line coverage ≥ 90%.

## Pre-change quality gate
`./mvnw test` → ✅ exit 0.

## Tests added
| File | Tests | What they cover |
|---|---|---|
| `domain/model/InventoryTest.java` | 27 | **Construction:** merging, dropping zero counts, rejecting negative counts in `builder` and `of`, defensive copy, unmodifiable sorted `asMap`, equal empties. **`count` / `totalCount`.** **`covers`:** surplus, exact, short by one, wrong colour, empty. **`missing`:** positive deficits only, empty when covered. **`plus`:** sum, operands unchanged, pooled inventories covering what neither covers alone. **`min`:** lower count, symmetry, covered by both operands, empty. **Value semantics:** equals, hashCode, toString. |
| `domain/model/PieceTest.java` | 5 | Equality, colour distinguishes pieces, null and blank design id rejected, ordering by design id then colour |
| `domain/model/DomainRecordsTest.java` | 6 | Null checks on `User` and `BrickSet`, optional set number, `canBuildAlone`, defensive list copies in `CollaborationResult` and `CustomBuildResult` |

Tests use the real colour codes from `/api/colours` (White = 1, Red = 5, Blue = 7), including the README example set.

`DomainRecordsTest` goes slightly beyond "Inventory and Piece". It was added because the first run left the package at 76.7%, below this subtask's ≥90% criterion, and the records' validation and defensive copying are real behaviour.

## Making up for the missing RED phase (deviation from CLAUDE.md §15.0)
These tests were written after the code, so they were never seen failing. To show they can detect real bugs, four deliberate defects were introduced into `Inventory.java` one at a time, and the tests were run against each. The file was then restored from a backup, and `diff` confirmed it was identical.

| Defect | Caught? | Failing tests |
|---|---|---|
| `covers`: `>=` changed to `>` | ✅ | 4 (exact quantities, surplus, pooled, min covered by both) |
| `min`: `Math.min` changed to `Math.max` | ✅ | 3 |
| `missing`: non-positive deficits kept | ✅ | 1 error (negative count rejected) |
| `plus`: other side ignored | ✅ | 2 |

## Javadoc (CLAUDE.md §12.2)
- `Inventory`: every public method and every `Builder` method now has a description plus `@param`, `@return` and `@throws` where they apply. The `equals`, `hashCode` and `toString` overrides inherit their docs (documenting them would be an "obvious" comment under §12.1).
- `Piece`: record-level `@param`s, the compact constructor's `@throws`, and `compareTo`.
- Checked with `javadoc -Xdoclint:all` on both files: 0 warnings, 0 errors.
- **No logic was changed.** All 39 tests pass on the documented code.

## Post-change quality gates
| Gate | Result |
|---|---|
| `./mvnw clean package` (compile, test, package) | ✅ exit 0, 39 tests, 0 failures, jar built |

## Coverage
| Scope | Before | After |
|---|---|---|
| `domain.model`, lines | 0/73 (0%) | **71/73 (97.3%)** ✅ |
| `domain.model`, branches | 0/22 (0%) | **22/22 (100%)** |
| `Inventory`, `Inventory.Builder`, `Piece` | 0% | 100% lines and branches |
| Project total, lines | 58/338 (17.2%) | 129/338 (38.2%) |
| Project total, branches | 1/108 (0.9%) | 23/108 (21.3%) |

## Correction (added during subtask 06)
This subtask claimed `domain.model` Javadoc was complete for its scope, but doclint was only run on `Inventory.java` and `Piece.java`.
- `CollaborationResult` and `CustomBuildResult` had 5 doclint warnings: no main description, and no comment on the constructor or `canBuildAlone`.
- These were found by an **unfiltered** doclint run in subtask 06 and fixed there. See audit 06.
- From subtask 06 on, doclint runs over whole layers without filtering by file name.

## Notes and follow-ups
- `User` shows 3/5 lines even though all three null checks are tested. This looks like JaCoCo's line accounting for record compact constructors; it doesn't affect the criterion.
- `User` and `BrickSet` have no record-level `@param` Javadoc yet. They are outside this subtask's scope and will be added when those types are touched in subtask 03.
- No commits made.

## Files changed
- `src/main/java/org/work/buildercatalogue/domain/model/Inventory.java` (Javadoc only)
- `src/main/java/org/work/buildercatalogue/domain/model/Piece.java` (Javadoc only)
- `src/test/java/org/work/buildercatalogue/domain/model/InventoryTest.java` (new)
- `src/test/java/org/work/buildercatalogue/domain/model/PieceTest.java` (new)
- `src/test/java/org/work/buildercatalogue/domain/model/DomainRecordsTest.java` (new)
- `.claude/tasks/subtasks.md` (status)
