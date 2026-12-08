# Audit 03 — `BuildabilityCalculator`

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
- Add unit tests for `BuildabilityCalculator`, the domain service behind the core README question ("which sets can brickfan35 build?").
- Complete its Javadoc.
- Add the record Javadoc for `User` and `BrickSet` deferred from subtask 02.

## Pre-change quality gate
`./mvnw test` → ✅ exit 0.

## Tests added: `domain/service/BuildabilityCalculatorTest.java` (7 tests)
| Test | Behaviour |
|---|---|
| `canBuildWhenInventoryHasEveryPieceInSufficientQuantity` | Surplus is fine (README example set) |
| `cannotBuildWhenOnePieceIsShortByOne` | Off by one in a single piece blocks the build |
| `cannotBuildWithTheRightPiecesInTheWrongColour` | Colour is part of a piece's identity |
| `buildableSetsKeepsOnlyBuildableOnesSortedByName` | Filtering plus deterministic ordering |
| `eachSetIsJudgedIndependentlyNotCumulatively` | **Interpretation:** each set is checked on its own, not against a shrinking pool of pieces |
| `userWithNoPiecesCanBuildNothing` | Empty inventory |
| `noSetsMeansNothingToBuild` | Empty catalogue |

### Interpretation recorded for the interview
The README asks which sets the user *can build*. The implementation answers per set: a set is listed if the user's whole inventory covers it. It does **not** answer "which sets can be built at the same time", which would be a packing or optimisation problem. `eachSetIsJudgedIndependentlyNotCumulatively` and the method's Javadoc make this explicit.

## Making up for the missing RED phase (deviation from CLAUDE.md §15.0)
Three deliberate defects were introduced into `BuildabilityCalculator.java`, one at a time. The file was then restored from a backup, and `diff` confirmed it was identical.

| Defect | Caught? | Failing tests |
|---|---|---|
| `canBuild` always returns `true` | ✅ | 4 |
| Sorting removed | ✅ | 1 |
| Filter inverted | ✅ | 3 |

## Javadoc (CLAUDE.md §12.2)
- **`BuildabilityCalculator`:** `canBuild` and `buildableSets` got a description, `@param` and `@return`. Doclint flagged the implicit default constructor, so an explicit, documented no-argument constructor was added. That is the only non-comment change, and behaviour is unchanged.
- **`User`:** record-level `@param`s and the compact constructor's `@throws`.
- **`BrickSet`:** record-level `@param`s (noting that `setNumber` may be null) and the compact constructor's `@throws`.
- `javadoc -Xdoclint:all` on the changed files: 0 warnings, 0 errors.

## Post-change quality gates
| Gate | Result |
|---|---|
| `./mvnw clean package` (compile, test, package) | ✅ exit 0, 46 tests, 0 failures, jar built |

## Coverage
| Scope | Before | After |
|---|---|---|
| `BuildabilityCalculator` | 0/6 lines | **7/7 (100%)** |
| `User` | 3/5 lines | **5/5 (100%)**; the 3/5 noted in audit 02 is resolved |
| `BrickSet` | 5/5 lines | 5/5 (100%) |
| Project total, lines | 129/338 (38.2%) | 137/339 (40.4%) |
| Project total, branches | 23/108 (21.3%) | 23/108 (21.3%); the calculator has no branches |

## Notes
- No commits made.

## Files changed
- `src/main/java/org/work/buildercatalogue/domain/service/BuildabilityCalculator.java` (Javadoc plus an explicit no-argument constructor)
- `src/main/java/org/work/buildercatalogue/domain/model/User.java` (Javadoc only)
- `src/main/java/org/work/buildercatalogue/domain/model/BrickSet.java` (Javadoc only)
- `src/test/java/org/work/buildercatalogue/domain/service/BuildabilityCalculatorTest.java` (new)
- `.claude/tasks/subtasks.md` (status)
