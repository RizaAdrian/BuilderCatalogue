# Audit 14 — BipartiteMatcher

**Date:** 2026-12-08
**Scope:** Package-private Kuhn's matcher in `domain/service`. It decides whether every left vertex can get its own right vertex (later: whether every set colour can get its own replacement colour). Plan of record: `.claude/plans/colour-substitution-plan.md`. No wiring and no behaviour change to existing code.

**Files changed:**
- `src/main/java/org/work/buildercatalogue/domain/service/BipartiteMatcher.java` (new)
- `src/test/java/org/work/buildercatalogue/domain/service/BipartiteMatcherTest.java` (new, written by `qa-tester`; not edited by the back-end agent)
- `.claude/tasks/subtasks.md` (status)

## API

`static Optional<int[]> matchAll(List<List<Integer>> candidates, int rightCount)`. `result[i]` is the right vertex of left vertex `i`. Empty if no matching covers every left vertex. An empty left side gives a present, empty array.

Left vertices are handled in index order and candidates in list order, so the result is deterministic. All candidates are validated before matching starts, so a bad id is reported even when the answer would be empty. A negative `rightCount` or an out-of-range candidate throws `IllegalArgumentException`. Early exit when left count > right count. Complexity O(V·E).

## TDD evidence

| Phase | Evidence |
|-------|----------|
| RED (`qa-tester`) | `BipartiteMatcherTest` failed to compile: `cannot find symbol: class BipartiteMatcher` |
| GREEN, first run | 22 tests, 21 pass, 1 error: `givesTheSameResultForTheSameInputEveryTime:122 NoSuchElement No value present` |
| GREEN, after test fix | 22 tests, 0 failures, 0 errors |
| REFACTOR | None needed. The code is two short private helpers (`validate`, `tryAssign`) plus the entry point; no duplication. |

### Mistake and catch

The RED test `givesTheSameResultForTheSameInputEveryTime` had an impossible input: four left vertices with candidates only in {0,1,2}, so by pigeonhole no matching exists, yet the test called `orElseThrow()`. The RED step could not catch it because the class did not compile. It surfaced in GREEN. The back-end agent did not change the test or bend the implementation; it stopped and reported. `qa-tester` changed only the last candidate list to `[0,2,3]`, and the test then passed with the unchanged implementation.

## Deliberate defect check

Defect: removed the augmenting recursion (`|| tryAssign(leftOfRight[right], ...)`), which makes the matcher greedy.

| Result | Detail |
|--------|--------|
| 5 of 22 failed | `reassignsAnEarlierVertexWhenAnAugmentingPathIsNeeded`, `reassignsAChainOfThreeVerticesToFitTheLastOne`, and 3 cases of `producesAValidMatchingCoveringEveryLeftVertex` |

The file was restored from a backup kept outside the repo; `cmp` confirmed it byte-identical and the 22 tests passed again.

## Quality gates

| Gate | Before | After |
|------|--------|-------|
| compile | ✅ | ✅ |
| test | ✅ 146 tests | ✅ 168 tests (+22), 0 failures, 0 errors |
| package + JaCoCo check | ✅ | ✅ "All coverage checks have been met" |
| coverage (whole project) | not recorded | instructions 99.0%, branches 99.3%, lines 98.4%, methods 99.3% |
| `BipartiteMatcher` | n/a | 100% instructions, branches, lines and methods (28/28 branches) |

Commands: `mvn -B clean package` (Homebrew Maven 3.9.16; `.mvn/wrapper/` is missing). `ArchitectureTest` stays green (8 tests).

## Decisions and known limitations

- `tryAssign` recurses once per level of the augmenting path. The depth is bounded by the number of left vertices. That is a handful of colours here, so there is no stack risk; very large graphs would need an iterative version.
- Duplicate candidates inside one list are harmless (the second is skipped via `visited`).
- Null lists or null elements are not validated and give a `NullPointerException`. Callers are internal domain code.
- The class is not used yet; wiring belongs to a later subtask.

## Team review (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer | 9.6 | none |
| qa-tester (verify; re-ran `mvn -B clean package`: 168 tests, coverage met, matcher 100% on every metric) | 9.5 | none |
| **Average** | **9.55**: approved (≥ 9.5) | |

Optional findings, left for the owner to accept or reject at human review:
1. No test checks that validation runs **before** the `leftCount > rightCount` early exit (e.g. `matchAll([[9],[0],[0]], 1)` should throw). Today's code does that, but moving the early exit would pass every test. (code-reviewer)
2. Two tests assert exact arrays tied to Kuhn's ordering (single augmenting path, 3-step chain). They would fail on another correct algorithm. Add a comment that the ordering is pinned on purpose, or switch them to `assertIsValidMatching`. (qa-tester)
3. Null input and duplicate candidates are not tested or documented. Null gives an NPE; duplicates are harmless. (qa-tester)
4. Cosmetic: lines 67 and 101 run past 100 characters, and the message reads "outside 0..-1" when `rightCount` is 0. (code-reviewer)
5. The determinism test is weak evidence, since it can only fail on non-determinism within one JVM. (code-reviewer)

## Post-review addition (owner-approved, 2026-12-08)

Review finding 1 was accepted. `qa-tester` added `rejectsAnOutOfRangeCandidateEvenWhenThereAreMoreLeftThanRightVertices` to `BipartiteMatcherTest`: `matchAll([[9],[0],[0]], 1)` must throw `IllegalArgumentException`. Left count 3 exceeds right count 1, so only validation running first can report the bad id 9.

| Step | Result |
|------|--------|
| Against the current code | passes (`BipartiteMatcherTest`: 23 tests, 0 failures) |
| Mutation: early exit `leftCount > rightCount` moved above `validate(...)` (main file backed up to the scratchpad first) | 23 tests, 2 failures: the new test (line 159) and `rejectsANegativeRightCount` (line 165) |
| Restore from backup | `cmp` reports the file byte-identical; 23 tests, 0 failures |

The new test is therefore not vacuous. The mutation also breaks the existing negative-`rightCount` test, which shows validation order was already partly pinned. The new test pins it for the out-of-range candidate case. No production code changed.
