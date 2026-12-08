# Audit 16 — Colour-substitution use case, service and wiring

**Date:** 2026-12-08
**Scope:** Inbound port `FindColourSubstitutionsUseCase`, its implementation `ColourSubstitutionService`, and two `@Bean`s in `BeanConfig` (`ColourSubstitutionFinder`, `FindColourSubstitutionsUseCase`). Same pattern as `FindBuildableSetsUseCase` / `BuildableSetsService`. No controller yet (later subtask). No change to existing production behaviour.

**Files changed:**
- `src/main/java/org/work/buildercatalogue/application/port/in/FindColourSubstitutionsUseCase.java` (new)
- `src/main/java/org/work/buildercatalogue/application/service/ColourSubstitutionService.java` (new)
- `src/main/java/org/work/buildercatalogue/config/BeanConfig.java` (two beans, three imports)
- `src/test/java/org/work/buildercatalogue/application/service/ApplicationServicesTest.java` (`@Nested FindColourSubstitutions`: 3 tests at RED, 5 after review round 1; `qa-tester`, not edited by back-end-agent)
- `src/test/java/org/work/buildercatalogue/BuilderCatalogueApplicationTests.java` (`colourSubstitutionUseCaseIsWiredToItsService`, plus `colourSubstitutionFinderBeanExists` from review round 1; `qa-tester`, not edited by back-end-agent)
- `.claude/tasks/subtasks.md` (status)

## Scope note

`git status` also shows two other modified files: `.claude/docs/audits/15-colour-substitution-finder.md` (post-review addition of the permanent oracle test, owner-approved) and `.claude/tasks/subtasks.md` (subtask 15 set to reviewed, 16 to in progress). Both belong to the owner-approved subtask 15 follow-ups, not to subtask 16's code.

## API

- `findColourSubstitutions(username)`: loads the user (`UserNotFoundException` if absent) BEFORE loading sets, then returns `finder.findSubstitutableSets(user, loadSetPort.findAllSets())`.
- `ColourSubstitutionService` has no Spring imports; `ArchitectureTest` unchanged and green.

## TDD evidence

| Phase | Evidence |
|-------|----------|
| RED (`qa-tester`, verified by main session) | Test compilation failed only with `cannot find symbol` for `FindColourSubstitutionsUseCase` and `ColourSubstitutionService` |
| GREEN | Port, service and beans written; full run: 214 tests, 0 failures (217 after review round 1) |
| REFACTOR | Nothing to extract: the service mirrors `BuildableSetsService` line for line |

| Test | Covers |
|------|--------|
| `returnsTheSetsBuildableOnlyThroughASubstitutionWithTheirScheme` | happy path, scheme red -> blue |
| `excludesTheSetsTheUserCanAlreadyBuild` | already-buildable set excluded |
| `unknownUserFailsFastWithoutLoadingSets` | 404 cause, no `findAllSets` call |
| `colourSubstitutionUseCaseIsWiredToItsService` | bean exists and is a `ColourSubstitutionService` |
| `returnsNothingForAUserWithAnEmptyInventory` (round 1) | empty inventory → empty list |
| `returnsNothingWhenTheCatalogueHasNoSets` (round 1) | no sets → empty list, no exception |
| `colourSubstitutionFinderBeanExists` (round 1) | the finder bean exists |

## Deliberate defect checks

Backups in the scratchpad; each file restored and verified with `cmp`.

| Defect | Caught by |
|--------|-----------|
| (a) load sets before checking the user | `ApplicationServicesTest.unknownUserFailsFastWithoutLoadingSets` (1 failure) |
| (b) remove the use-case `@Bean` | `BuilderCatalogueApplicationTests.colourSubstitutionUseCaseIsWiredToItsService` and `contextLoads` (2 errors, `UnsatisfiedDependency`) |

## Quality gates

| Gate | Before | After |
|------|--------|-------|
| compile | tests did not compile (RED) | ✅ |
| test | 210 existing green (209 + oracle test) | ✅ 214 tests at GREEN; **217** after review round 1; 0 failures, 0 errors, 0 skipped |
| package + JaCoCo check | n/a | ✅ "All coverage checks have been met" |
| coverage (project) | 99.1% instr, 99.4% branches (audit 15) | instructions 99.1%, branches 99.4%, lines 98.6%, methods 99.4% |
| `ColourSubstitutionService` | n/a | 100% instructions, lines, methods (no branches) |

Command: `mvn -B clean package` (Homebrew Maven; `.mvn/wrapper/` is missing). The final gate was re-run after the defect experiments and restoration.

## Decisions and notes

- Bean method parameters wrap over two lines to stay readable; otherwise identical to neighbouring beans.
- Defect (b) also fails `contextLoads`, since the test class autowires the new port.
- Nothing was disputed in the tests.

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer | 9.6 | none |
| qa-tester | 9.0 | none |
| **Average** | **9.3**: below 9.5, so every issue was fixed and both reviewers review again | |

Fixes:
| # | Issue (reviewer) | Fix |
|---|---|---|
| 1 | No service test for an empty inventory (qa) | `returnsNothingForAUserWithAnEmptyInventory` |
| 2 | No service test for an empty catalogue (qa) | `returnsNothingWhenTheCatalogueHasNoSets` |
| 3 | `excludesTheSetsTheUserCanAlreadyBuild` passed on an empty result (qa, cr) | Now `containsExactly("red-small")`. Mutation: replacing the set load with `List.of()` now fails it. |
| 4 | Wiring test did not check the finder bean (qa) | `colourSubstitutionFinderBeanExists`. Mutation: removing the finder `@Bean` fails it, along with the other 2 context tests, because the use case depends on the finder. |
| 5 | Bean Javadoc said only "stretch goal 3" (cr) | Now says "stretch goal 3 (colour substitution)" |
| 6 | Audit didn't explain the other modified files (cr) | Scope note added |

After fixes: the main session re-ran `mvn -B clean package`: **217 tests** (214 + 3), 0 failures, coverage check met. `src/main` is unchanged apart from the Javadoc wording.

## Team review: round 2 (fresh reviewers, CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (confirmed all 6 round-1 fixes) | 9.5 | none |
| qa-tester (confirmed all 6 round-1 fixes; its own `mvn -B clean package`: 217 tests, coverage met) | 9.5 | none |
| **Average** | **9.5**: approved | |

Fixed during round 2 (code-reviewer findings 1–2):
- This audit's file list, test table and gate rows still showed the RED/GREEN counts. They now also give the round-1 counts.
- A stray blank line in the imports of `BuilderCatalogueApplicationTests` was removed.

**Process note.** qa-tester's first build in round 2 failed with `NoClassDefFoundError` (13 failures, 98 errors); its clean re-run was green.
- qa-tester suspected IntelliJ. The likelier cause is that the main session ran `mvn test` at the same moment, and both runs shared `target/`.
- **Lesson:** never run two Maven builds on one project at once.
- The main session then ran `mvn -B clean package` alone: 217 tests, 0 failures.

Optional findings, left for the owner:
1. The wiring tests check bean types, not that the real adapter is passed as both ports; the controller/integration subtask can cover that. (qa)
2. `colourSubstitutionFinderBeanExists` asserts only `isNotNull()`. The `@Autowired` field already fails context startup if the bean is missing. (cr, qa)
3. No service-level test that the result stays sorted by name; the finder's own tests pin the sort. (qa)
4. `excludesTheSetsTheUserCanAlreadyBuild` overlaps with the happy-path test; it is kept because it names the behaviour. (cr)
5. No null/blank username test, consistent with the sibling services. (qa)
