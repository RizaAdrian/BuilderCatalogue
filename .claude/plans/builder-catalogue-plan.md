# Builder Catalogue Challenge — Hexagonal Implementation Plan

## Context
`README.md` asks which sets user **brickfan35** can build from their own inventory. Two stretch goals are also in scope:
- which users **landscape-artist** could pool pieces with to build **tropical-island**
- the largest custom build **megabuilder99** can design that at least 50% of the other users could complete

The project is a Spring Boot 4.2 / Java 21 application. It is structured as a **hexagonal (ports & adapters)** architecture, so the domain stays framework-free and testable on its own.

Agreed decisions:
- REST interface.
- Scope is the core question plus stretch goals 1 and 2. The dr_crocodile colour-substitution goal was out of scope here. **Update 2026-12-08:** the owner brought it into scope; its plan of record is `colour-substitution-plan.md` (subtasks 14–18).
- API base URL: `https://d30r5p5favh3z8.cloudfront.net`.
- **Process deviation, approved by the project owner:** the main code was written before its tests. Tests are added now, subtask by subtask (see `.claude/tasks/subtasks.md`). This goes against CLAUDE.md §15.0 and is recorded in `.claude/docs/builder-catalogue.md`.

## Verified API facts (checked live)
- `GET /api/users` returns `{"Users":[{id, username, location, brickCount}]}`. There are 11 users.
- `GET /api/user/by-username/{u}` returns a summary only.
- `GET /api/user/by-id/{id}` returns the summary plus `collection:[{pieceId, variants:[{color:"155", count}]}]`. **The colour is a string.**
- `GET /api/sets` returns `{"Sets":[{id, name, setNumber, totalPieces}]}`. There are 15 sets.
- `GET /api/set/by-name/{n}` returns a summary only.
- `GET /api/set/by-id/{id}` returns `{id, name, setNumber, pieces:[{part:{designID, material:152, partType}, quantity}]}`. **The colour is a number.**
- An unknown user, set or id returns **HTTP 403 with an HTML body**, not 404.

## Package layout (`org.work.buildercatalogue`)
```
domain/model/         Piece, Inventory, User, BrickSet, CollaborationResult, CustomBuildResult
domain/service/       BuildabilityCalculator, CollaborationFinder, CustomBuildPlanner, Combinations
domain/exception/     UserNotFoundException, SetNotFoundException
application/port/in/  FindBuildableSetsUseCase, FindCollaboratorsUseCase, PlanCustomBuildUseCase
application/port/out/ LoadUserPort (findByUsername, findAllUsers), LoadSetPort (findByName, findAllSets)
application/service/  BuildableSetsService, CollaborationService, CustomBuildService
adapter/in/web/       CatalogueController, CatalogueResponses, GlobalExceptionHandler
adapter/out/catalogue/ CatalogueApiClient, CatalogueApiDtos, CatalogueMapper, CatalogueApiAdapter
config/               CatalogueApiProperties, BeanConfig
```
Dependency direction is `adapter` → `application` → `domain`. Domain and application classes have no Spring annotations. They are wired in `config/BeanConfig`.

## Algorithms
- **Buildable sets:** the user's inventory `covers` the set's requirements, i.e. holds at least the required count of every (design, colour) piece.
- **Collaborators:**
  - Compute the deficit as the user's inventory `missing` the set's requirements.
  - Only users who own at least one missing piece are candidates.
  - Try groups of size 1, 2, … and return every group of the first size that has any group covering the deficit.
- **Custom build:**
  - For a fixed group of users, the possible build is the element-wise `min` of the designer's inventory and every member's inventory.
  - Adding a member can only shrink that minimum, so the best group always has exactly k = ⌈threshold·n⌉ users.
  - Exact search over C(n, k) groups: C(10,5) = 252 today.
  - If that is too large, a greedy fallback is used.

## REST endpoints
- `GET /api/users/{username}/buildable-sets`
- `GET /api/users/{username}/collaborators?set={name}`
- `GET /api/users/{username}/custom-build?threshold=0.5`
- An unknown user or set returns 404 (ProblemDetail). A bad threshold returns 400.

## Verification
- Quality gates (CLAUDE.md §15.0.1): `./mvnw compile`, `./mvnw test`, `./mvnw package`.
- Coverage target: ≥ 80% lines and statements, ≥ 75% branches (CLAUDE.md §7.2). Measured with JaCoCo.
- End to end: `./mvnw spring-boot:run`, curl the three endpoints, then cross-check the brickfan35 result against the raw API.
