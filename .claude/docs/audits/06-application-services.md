# Audit 06 — Application services

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
- Test the three application services (`BuildableSetsService`, `CollaborationService`, `CustomBuildService`) with in-memory fakes of `LoadUserPort` and `LoadSetPort`, without a Spring context.
- Complete the Javadoc for the application layer and the domain exceptions.

## Pre-change quality gate
`./mvnw test` → ✅ exit 0.

## Test design
- **`InMemoryCatalogue`** is one test double that implements both outbound ports. It counts calls to `findAllUsers`, `findAllSets` and the set-by-name lookup.
  - The counts matter because in production each "find all" means one HTTP call per user or set, so failing fast is a real behaviour worth asserting.
- The services are tested with the **real domain services**. Those are pure Java, so no mocks are needed and each test runs a full use-case slice.

## Tests added: `application/service/ApplicationServicesTest.java` (8 tests)
| Use case | Test | Behaviour |
|---|---|---|
| Buildable sets | `returnsTheSetsTheUserCanBuild` | Happy path through the port and the calculator |
| | `unknownUserFailsFastWithoutLoadingSets` | `UserNotFoundException` with its message; `findAllSets` never called |
| Collaborators | `returnsMissingPiecesAndCollaborators` | Happy path: deficit plus helper group |
| | `unknownUserFailsBeforeTheSetIsLookedUp` | User checked first; no set lookup and no user list load |
| | `unknownSetFailsWithoutLoadingAllUsers` | `SetNotFoundException` with its message; `findAllUsers` never called |
| Custom build | `plansAgainstEveryOtherUser` | Happy path; designer excluded; result capped by the designer's inventory |
| | `unknownUserFailsFastWithoutLoadingAllUsers` | `findAllUsers` never called |
| | `invalidThresholdIsRejectedOnlyAfterUsersAreLoaded` | **Pins current behaviour** (see finding 1) |

## Making up for the missing RED phase (deviation from CLAUDE.md §15.0)
Mutations were applied with a small helper that replaces exactly one text match and fails loudly otherwise. All three files were restored from backups, and `diff` confirmed they were identical.

| Defect | Caught? | Failing tests |
|---|---|---|
| A1: sets never passed to the calculator | ✅ | 1 |
| A2: sets loaded before the user check | ✅ | 1 |
| A3: all users loaded before the lookups | ✅ | 2 |
| A4: set looked up before the user | ✅ | 1 |
| A5: no other users given to the finder | ✅ | 1. The first attempt **did not compile** (`List` not imported in `CollaborationService`), so it was not counted. It was re-run with `java.util.List` and was caught. |
| A6: only the designer given to the planner | ✅ | 2 |
| A7: users loaded before the designer check | ✅ | 2 |

## Findings (documented, not changed, per CLAUDE.md §15.0.1)
1. **The threshold is validated late.** `CustomBuildService` validates the threshold only inside `CustomBuildPlanner.plan`, after `findAllUsers()` has run.
   - In production that is about 12 HTTP calls (1 lookup, 1 list and 10 details, fewer once cached) before a request with `threshold=2` is rejected with 400.
   - Side effect: an unknown user **and** a bad threshold gives 404, not 400.
   - Pinned by `invalidThresholdIsRejectedOnlyAfterUsersAreLoaded`.
   - Possible fix: validate in the controller (Bean Validation `@DecimalMin` / `@DecimalMax`, which CLAUDE.md §1 lists as preferred) or at the start of the service. That test would then be updated. **Needs your approval.**
2. **`findAllUsers` includes the requesting user.** Both domain services filter them out by id, and that is tested at both layers. It is noted here so the contract is explicit in the port Javadoc ("all users in the catalogue").

## Javadoc (CLAUDE.md §12.2)
- **Inbound ports:** each use-case method documents `@param`, `@return` and `@throws`, including which check comes first.
- **Outbound ports:** each method is documented, including that "find all" may be expensive.
- **Services:** class and constructor docs. The `@Override` methods inherit the use-case contract, which is written once on the interface.
- **`UserNotFoundException` / `SetNotFoundException`:** class and constructor docs.
- **Missed in subtask 02, fixed here:** `CollaborationResult` and `CustomBuildResult` had 5 doclint warnings. They were missed because earlier doclint runs were filtered to the changed files. Audit 02 has a correction note.
- `javadoc -package -Xdoclint:all` over **all** of `domain` and `application`, unfiltered: **0 warnings, 0 errors**.
- **No logic was changed.**

## Post-change quality gates
| Gate | Result |
|---|---|
| `./mvnw clean package` (compile, test, package) | ✅ exit 0, 94 tests, 0 failures, jar built |

## Coverage
| Scope | Before | After |
|---|---|---|
| Application services (3 classes) | 14/25 lines (via `contextLoads` only) | **25/25 (100%)** |
| Domain exceptions | 0/4 | **4/4 (100%)** |
| **Domain + application layers** | — | **218/218 lines (100%), 86/86 branches (100%)** |
| Project total, lines | 235/339 (69.3%) | 250/339 (73.7%) |
| Project total, branches | 86/108 (79.6%) | 86/108 (79.6%) |

What remains uncovered is the adapters and the main method, which subtasks 07 and 08 cover.

## Open decisions for the project owner
- Finding 1 above: validate the threshold early?
- From audit 04: fix `Combinations.count` early saturation?
- From audit 05: clamp vanishingly small thresholds to at least 1 user?

## Notes
- No commits made.

## Files changed
- `src/main/java/org/work/buildercatalogue/application/port/in/*.java` (3 files, Javadoc only)
- `src/main/java/org/work/buildercatalogue/application/port/out/*.java` (2 files, Javadoc only)
- `src/main/java/org/work/buildercatalogue/application/service/*.java` (3 files, Javadoc only)
- `src/main/java/org/work/buildercatalogue/domain/exception/*.java` (2 files, Javadoc only)
- `src/main/java/org/work/buildercatalogue/domain/model/CollaborationResult.java`, `CustomBuildResult.java` (Javadoc only, missed in 02)
- `src/test/java/org/work/buildercatalogue/application/service/InMemoryCatalogue.java` (new)
- `src/test/java/org/work/buildercatalogue/application/service/ApplicationServicesTest.java` (new)
- `.claude/docs/audits/02-inventory-and-piece.md` (correction note)
- `.claude/tasks/subtasks.md` (status)
