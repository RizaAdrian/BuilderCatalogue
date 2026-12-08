# Audit 05 — `CustomBuildPlanner`

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
- Add unit tests for `CustomBuildPlanner` (stretch goal 2: the largest piece collection megabuilder99 can use so that ≥50% of other users could build it).
- Complete its Javadoc.

## Pre-change quality gate
`./mvnw test` → ✅ exit 0.

## Correctness argument, reviewed before testing
- For a fixed group, the best collection is the element-wise `min` of the designer's and members' inventories.
- `min` can only shrink as members are added, so the optimum is always a group of exactly k = ⌈threshold·n⌉ users.
- So the exact search over C(n,k) groups is complete. Today that is C(10,5) = 252.

## Tests added: `domain/service/CustomBuildPlannerTest.java` (15 tests, 4 of them parameterised)
| Test | Behaviour |
|---|---|
| `findsTheBestGroupWherePerPieceReasoningWouldFail` | **Key interview example:** taking, for each piece, the count half the users own adds up to 18 pieces that *nobody* can build. The real answer is 11 pieces (A10 + B1) that u1 and u2 both own. |
| `neverUsesPiecesTheDesignerDoesNotOwn` | The designer's inventory caps the result |
| `resultIsBuildableByAtLeastTheRequiredShareOfOtherUsers` | Invariant: ≥ k users, and each listed user really covers the result |
| `listsEveryUserWhoCanBuildNotJustTheRequiredNumber` | `usersAbleToBuild` may exceed k |
| `thresholdOfOneRequiresEveryOtherUser` | threshold 1.0 gives the min over everyone |
| `requiredUserCountRoundsUp` | 0.5 × 3 = 1.5 gives k = 2 |
| `requiredUserCountToleratesFloatingPointNoise` | 0.07 × 100 = 7.000000000000001 gives k = 7, not 8 |
| `withNoOtherUsersTheWholeInventoryIsAvailable` | Empty catalogue |
| `rejectsThresholdsOutsideZeroToOne` (×4) | 0, −0.5, 1.0001 and NaN are rejected |
| `greedyFallbackGivesTheExactAnswerWhenEachDropIsClearlyBest` | Greedy is optimal on a "ladder" of inventories |
| `greedyFallbackIsValidButCanMissTheOptimum` | **Pins the documented heuristic limitation:** greedy gets 6, exact gets 10 |
| `vanishinglySmallThresholdRequiresNoUsers` | Pins a known edge case (see below) |

## Mistakes found in my own tests, and corrected
1. **Wrong expected value.**
   - What happened: the first version of the "greedy matches exact" test reused the data from the key example.
   - Working it through by hand showed greedy is *suboptimal* there. Every first drop ties at 1 piece, greedy drops u1, and it ends at 8 pieces instead of 11.
   - Fix: the test was replaced with a ladder dataset where greedy is provably optimal, before it was ever run.
2. **A false claim about floating-point noise.**
   - What happened: I first assumed 0.3 × 10 = 3.0000000000000004. A deliberate break that removed the tolerance was **not** caught by that test, which exposed the error: in Java, 0.3 × 10 is exactly 3.0.
   - A jshell search found no overshoot for any 1–100% threshold with ≤ 20 users. With ≤ 1,000 users it found **0.07 × 100 = 7.000000000000001**.
   - Fix: the test now uses that verified case, and the deliberate break is now caught by it.
3. **An unverified performance claim.** A Javadoc draft said the 2,000,000-group limit "keeps a request well under a second". That was never measured, so it was removed.

## Making up for the missing RED phase (deviation from CLAUDE.md §15.0)
Each defect was introduced on its own. The file was then restored from a backup, and `diff` confirmed it was identical.

| Defect | Caught? | Failing tests |
|---|---|---|
| Designer not excluded from the other users | ✅ | 6 |
| Floating-point tolerance removed | ✅ | 2 (after correction 2) |
| Exact search keeps the *worst* group | ✅ | 4 |
| Always use greedy | ✅ | 2 |
| Every user listed as able to build | ✅ | 3 |
| Threshold upper bound not validated | ✅ | 1 |
| Greedy always drops the first user | ✅ | 2 |

## Findings (documented, not changed, per CLAUDE.md §15.0.1)
1. **Vanishingly small thresholds.** Because of the `1e-9` tolerance, a threshold where threshold·n < 1e-9 (e.g. 1e-12) gives k = 0, so no user is required.
   - This can't happen with realistic input, and the REST layer passes the threshold through as given.
   - Pinned by a test and described in `plan`'s Javadoc.
   - Possible fix: `Math.max(1, …)` when there are other users.
2. **Greedy is not optimal.** This was already documented in the class Javadoc. It is now pinned by a concrete counter-example test (6 vs 10). Greedy is only used above 2,000,000 candidate groups, which today's catalogue (252) is nowhere near.
3. **The cost of the exact search near its limit is unmeasured.** 2,000,000 groups × k `min` calls on real inventories could take seconds. If the catalogue grows, the limit should be benchmarked.

## Javadoc (CLAUDE.md §12.2)
- `DEFAULT_MAX_EXACT_COMBINATIONS`, both constructors, and `plan`. `plan`'s Javadoc covers `@param` (including the threshold tolerance and the edge case), `@return` and `@throws`.
- `javadoc -package -Xdoclint:all` on `CustomBuildPlanner`: 0 warnings, 0 errors.
- **No logic was changed.**

## Post-change quality gates
| Gate | Result |
|---|---|
| `./mvnw clean package` (compile, test, package) | ✅ exit 0, 86 tests, 0 failures, jar built |

## Coverage
| Scope | Before | After |
|---|---|---|
| `CustomBuildPlanner` | 0/51 lines | **51/51 lines, 24/24 branches (100%)** |
| Domain layer total | — | 189/193 lines (97.9%), 86/86 branches (100%). The 4 uncovered lines are the two exception classes, covered in subtask 06. |
| Project total, lines | 189/339 (55.8%) | 235/339 (69.3%) |
| Project total, branches | 62/108 (57.4%) | 86/108 (79.6%) |

## Notes
- Still open from audit 04: whether to fix `Combinations.count` early saturation. No decision yet; left unchanged.
- No commits made.

## Files changed
- `src/main/java/org/work/buildercatalogue/domain/service/CustomBuildPlanner.java` (Javadoc only)
- `src/test/java/org/work/buildercatalogue/domain/service/CustomBuildPlannerTest.java` (new)
- `.claude/tasks/subtasks.md` (status)
