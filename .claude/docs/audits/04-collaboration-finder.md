# Audit 04 — `CollaborationFinder` and `Combinations`

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
- Add unit tests for `CollaborationFinder` (stretch goal 1: who can landscape-artist pool pieces with to build tropical-island?) and its helper `Combinations`.
- Complete their Javadoc.

## Pre-change quality gate
`./mvnw test` → ✅ exit 0.

## Tests added
### `domain/service/CollaborationFinderTest.java` (11 tests)
| Test | Behaviour |
|---|---|
| `userWhoCanBuildAloneNeedsNoCollaborators` | No deficit, so no groups and `canBuildAlone` |
| `reportsWhatTheUserIsMissing` | Deficit = requirements − inventory |
| `returnsEverySingleUserWhoCoversTheDeficitAloneAndNoLargerGroups` | All minimal (size 1) answers; no pairs once singles exist |
| `fallsBackToPairsWhenNoSingleUserIsEnough` | Pooling; non-covering pairs excluded |
| `findsTheSmallestGroupEvenWhenItNeedsThreeUsers` | Search keeps growing past pairs |
| `returnsNoGroupsWhenEvenEveryoneTogetherFallsShort` | Impossible case |
| `wrongColourDoesNotHelp` | Colour is part of a piece's identity |
| `neverCountsTheUserAsTheirOwnCollaborator` | Guards against counting the user's own pieces twice |
| `ignoresUsersWhoHoldNoneOfTheMissingPieces` | Irrelevant users never appear |
| `maxGroupSizeBoundsTheSearch` | Size 2 gives nothing; size 3 finds the triple |
| `rejectsNonPositiveMaxGroupSize` | Constructor validation |

### `domain/service/CombinationsTest.java` (14 tests, 8 of them parameterised)
- Lexicographic enumeration, and the edge cases C(n,0), C(n,n) and impossible sizes.
- `count` against known values, including **C(10,5) = 252**, the custom-build search size today.
- `count` agrees with `forEach` for every n ≤ 8.
- `count` saturates instead of overflowing.

## Making up for the missing RED phase (deviation from CLAUDE.md §15.0)
Each defect was introduced on its own. Both files were then restored from backups, and `diff` confirmed they were identical.

| Defect | Caught? | Failing tests |
|---|---|---|
| The user is not excluded from the candidates | ✅ | 5 |
| Search starts at size 2 | ✅ | 1 |
| `maxGroupSize` ignored | ✅ | 1 |
| Relevance filter removed | ⚪ survived, **as predicted** | 0 |
| `forEach` bound off by one | ✅ | 6 errors |
| `count` saturation removed | ✅ | 1 |

The surviving defect is **equivalent**: users who hold none of the missing pieces can never be part of a *minimal* covering group, so the filter only reduces search time. Its survival confirms it is a pure performance optimisation and doesn't change results.

## Finding: `Combinations.count` saturates early (documented, not changed)
Each step multiplies before dividing, so the intermediate product overflows before the true result does. Checked against exact `BigInteger` values:

| Input | True value | Fits in a `long`? | `count()` returns |
|---|---|---|---|
| C(62,31) | 465,428,353,255,261,088 | yes | `Long.MAX_VALUE` |
| C(64,32) | 1,832,624,140,942,590,534 | yes | `Long.MAX_VALUE` |
| C(66,33) | 7,219,428,434,016,265,740 | yes | `Long.MAX_VALUE` |
| C(68,34) | 28,453,041,475,240,576,740 | no | `Long.MAX_VALUE` (correct) |

- **Impact today: none.** The only caller, `CustomBuildPlanner`, compares the result with a 2,000,000 limit. Any value in the affected range already means "use the greedy fallback".
- **Action:** documented in the method's Javadoc as a known limitation. Following CLAUDE.md §15.0.1 (no behaviour change without approval), the logic was **not** changed.
- **Possible fix if wanted:** `Math.multiplyExact`, or reduce by the GCD before multiplying.

## Javadoc (CLAUDE.md §12.2)
- **`CollaborationFinder`:** both constructors (`@param`, `@throws`) and `find` (`@param` and a detailed `@return` covering ordering and the empty cases).
- **`Combinations`:** the private constructor, `forEach` (including the warning that the array is reused) and `count` (including the limitation above).
- `javadoc -package -Xdoclint:all` on the changed files: 0 warnings, 0 errors.
- **No logic was changed.**

## Post-change quality gates
| Gate | Result |
|---|---|
| `./mvnw clean package` (compile, test, package) | ✅ exit 0, 71 tests, 0 failures, jar built |

## Coverage
| Scope | Before | After |
|---|---|---|
| `CollaborationFinder` | 0/33 lines | **33/33 lines, 18/18 branches (100%)** |
| `Combinations` | partial | **25/25 lines, 22/22 branches (100%)** |
| Project total, lines | 137/339 (40.4%) | 189/339 (55.8%) |
| Project total, branches | 23/108 (21.3%) | 62/108 (57.4%) |

## Notes
- No commits made.

## Files changed
- `src/main/java/org/work/buildercatalogue/domain/service/CollaborationFinder.java` (Javadoc only)
- `src/main/java/org/work/buildercatalogue/domain/service/Combinations.java` (Javadoc only)
- `src/test/java/org/work/buildercatalogue/domain/service/CollaborationFinderTest.java` (new)
- `src/test/java/org/work/buildercatalogue/domain/service/CombinationsTest.java` (new)
- `.claude/tasks/subtasks.md` (status)
