# Audit 15 — ColourSubstitution and ColourSubstitutionFinder

**Date:** 2026-12-08
**Scope:** Domain record `ColourSubstitution` and domain service `ColourSubstitutionFinder` (plan rules 1-8, `.claude/plans/colour-substitution-plan.md`). Pure Java, no wiring, no change to existing code. It builds on `BipartiteMatcher` (subtask 14), which is unchanged.

**Files changed:**
- `src/main/java/org/work/buildercatalogue/domain/model/ColourSubstitution.java` (new)
- `src/main/java/org/work/buildercatalogue/domain/service/ColourSubstitutionFinder.java` (new)
- `src/test/java/org/work/buildercatalogue/domain/model/ColourSubstitutionTest.java` (new, `qa-tester`; not edited)
- `src/test/java/org/work/buildercatalogue/domain/service/ColourSubstitutionFinderTest.java` (new, `qa-tester`; not edited)
- `.claude/tasks/subtasks.md` (status)

## API

- `ColourSubstitution(BrickSet set, Map<Integer,Integer> scheme)`: null-checks both, stores a sorted unmodifiable copy of the scheme. `changes()` returns only the entries with from != to, sorted, unmodifiable.
- `ColourSubstitutionFinder.findScheme(User, BrickSet)`: `Optional<ColourSubstitution>`.
- `ColourSubstitutionFinder.findSubstitutableSets(User, List<BrickSet>)`: skips sets the inventory already covers, drops sets with no scheme, sorts by set name.

Algorithm: group requirements by colour; index the user's distinct colours (taken from `Inventory.asMap()`, no new `Inventory` method); per set colour, candidates are the user colours holding every design of the group in sufficient quantity (own colour first, then ascending); `BipartiteMatcher.matchAll` picks an injective assignment; the result is mapped back to colour codes. A set with no requirements gets an empty scheme.

## TDD evidence

| Phase | Evidence |
|-------|----------|
| RED (`qa-tester`, verified by main session) | `mvn test -Dtest=ColourSubstitutionTest,ColourSubstitutionFinderTest,BipartiteMatcherTest`: compilation failure, 33 `cannot find symbol` errors, only for the two missing classes |
| GREEN | Both classes written, first run: `ColourSubstitutionTest` 13 and `ColourSubstitutionFinderTest` 27 tests, all pass (with `BipartiteMatcherTest`: 63 tests, 0 failures) |
| REFACTOR | Extracted `groupByColour`, `userColours`, `candidatesFor`, `canSupply`; `findScheme` stays one level of abstraction. Tests stayed green. No test file touched |

No test was wrong; no deviation from the RED expectations was needed.

## Deliberate defect checks

Each mutation was applied to `ColourSubstitutionFinder.java` (backup in the scratchpad), run against both new test classes (40 tests), then restored and checked with `cmp` (byte-identical each time).

| Defect | Failures | Caught by |
|--------|----------|-----------|
| (a) drop "own colour first" (plain ascending candidates) | 1 | `theOriginalColourIsTriedBeforeOtherColoursSoAnAlreadyBuildableSetIsNotShuffled` |
| (b) check each design independently (`anyMatch` instead of the whole group) | 2 | `forbidsSplittingAColourGroupAcrossTwoColours`, `shortByOneInEveryCandidateColourGivesNoScheme` |
| (c) do not exclude already-buildable sets | 4 | `excludesSetsThatAreAlreadyBuildableAsTheyAre`, `listsOnlyTheSetsBuildableThroughASubstitutionSortedByName`, `carriesTheSchemeOfEachSubstitutableSet`, `noSubstitutableSetsGivesAnEmptyList` |
| (d) first candidate per colour, no matcher (no injectivity) | 5 | `forbidsMergingTwoSetColoursIntoOneColour`, `findsASchemeThatNeedsAnEarlierColourToStepAside`, `neverMapsTwoSetColoursToTheSameColourEvenWhenQuantitiesWouldAllowIt`, `aSetUsingMoreColoursThanTheUserOwnsGivesNoScheme`, `returnsAValidSchemeWhenSeveralSchemesExist` |

All four defects are caught.

## Quality gates

| Gate | Before | After |
|------|--------|-------|
| compile | tests did not compile (RED state; 169 tests green before the RED files: audit 14's 168 plus the owner-approved validation-order test; corrected at review) | ✅ |
| test | n/a | ✅ 209 tests, 0 failures, 0 errors, 0 skipped |
| package + JaCoCo check | n/a | ✅ "All coverage checks have been met" |
| coverage (whole project) | 99.0% instr, 99.3% branches (audit 14) | instructions 99.1%, branches 99.4%, lines 98.6%, methods 99.4% |
| `ColourSubstitution` | n/a | 100% instructions, branches, lines, methods |
| `ColourSubstitutionFinder` | n/a | 100% instructions, branches, lines, methods |

Commands: `mvn -B clean package` (Homebrew Maven; `.mvn/wrapper/` is missing). `ArchitectureTest` green (8 tests). The final gate run happened before the defect experiments; every mutated file was restored and verified with `cmp`.

## Decisions and notes

- `findSubstitutableSets` excludes buildable sets with `Inventory.covers` (the cheap exact check) before calling `findScheme`, so `findScheme` still returns the identity scheme for a buildable set (as the tests require).
- An empty set (no requirements) is covered by any inventory, so `findSubstitutableSets` excludes it; `findScheme` alone returns an empty scheme.
- Candidate lists put the own colour at index 0, then ascending, so the result keeps colours where possible but is not guaranteed to have the fewest changes (rule 8).
- No `Inventory` change: distinct colours come from `asMap()`.
- Nothing was disputed in the tests.

## Team review (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (checked rules 1–8 against the code) | 9.6 | none |
| qa-tester (re-ran `mvn -B clean package`: 209 tests, coverage met, both new classes 100%) | 9.5 | none |
| **Average** | **9.55**: approved (≥ 9.5) | |

**Independent cross-check (qa-tester, outside the repo):**
- Method: a brute-force oracle enumerated every injective mapping for 400 random cases (seed 12345, ≤ 4 set colours, ≤ 5 user colours drawn from 6).
- Result: 129 feasible cases and 271 infeasible ones. 106 of the feasible cases changed at least one colour. **0 feasibility mismatches, 0 invalid schemes.**

Fixed at review: the baseline count in the gate table (168 → 169; code-reviewer finding 1).

Optional findings, left for the owner:
1. Keep the brute-force oracle as a permanent seeded test. It runs in milliseconds and is the check most likely to catch a subtle matcher bug. (qa-tester)
2. Add a determinism test for `findScheme` on the fixture that has several schemes. (code-reviewer)
3. `userColours` is recomputed for every set. Not a performance issue; leaving it is defensible. (code-reviewer)
4. Add a test where the same design appears in two set colours that compete for one user colour. The oracle exercised this randomly with no bug. (qa-tester)
5. Minor: no null-argument tests on the finder; no test that the returned list is unmodifiable; import order in the tests. (both)

## Post-review addition: permanent brute-force oracle test

Owner-approved at the subtask 15 review (optional finding 1). Tests only; no production change.

- **Test:** `ColourSubstitutionFinderOracleTest.finderAgreesWithBruteForceOnSeededRandomCases` (`src/test/java/org/work/buildercatalogue/domain/service/`).
- **Cases:** 400 random cases, `new Random(12345)`, up to 4 set colours, up to 5 user colours from a pool of 6, quantities 1-3. Deterministic.
- **Oracle:** enumerates every injective mapping of set colours onto colours 1-6 and checks stock directly. It does not use `BipartiteMatcher` or any finder helper.
- **Asserts:** feasibility agrees with `findScheme`; every returned scheme covers exactly the set colours, is injective and has enough stock; sanity guards (more than 50 feasible, more than 50 infeasible, more than 20 feasible with a changed colour) so the test cannot pass vacuously. A mismatch message shows the set requirements, the inventory and the returned scheme.
- **Runtime:** 0.13 s. Result on the real finder: 0 mismatches.
- **Proof it bites** (finder backed up to the scratchpad, restored and verified with `cmp`, `git status` clean for `src/main`):
  1. Stock check `>=` changed to `>`: test fails with a feasibility mismatch (the finder reports no scheme where the oracle finds one).
  2. Matcher replaced by "first unused candidate in order" (no augmenting path): test fails with a feasibility mismatch (returned scheme `null` where one exists).

## Post-review fix (found in subtask 18)

The subtask 15 spec asked for an explicit `public ColourSubstitutionFinder()`; it had been left implicit. Unfiltered doclint over all main files found it.

| Phase | Evidence |
|-------|----------|
| RED | `javadoc -quiet -package -Xdoclint:all ...` over `src/main/java`: `ColourSubstitutionFinder.java:37: warning: use of default constructor, which does not provide a comment` (1 warning) |
| GREEN | Added a documented public no-arg constructor (`/** Creates a finder. It holds no state, so one instance can be shared. */`), as in `BuildabilityCalculator`. Same command: no output, 0 warnings |

No test or other file changed. Maven was not run for this fix (another agent was reading `target/`); the main session runs the gate.
