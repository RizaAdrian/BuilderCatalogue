# Builder Catalogue

A Java 21 / Spring Boot service that reads a remote building-set catalogue and answers four questions about what users can build from the pieces they own.

## Contents
1. [Problem](#1-problem)
2. [Assumptions](#2-assumptions)
3. [How to Run](#3-how-to-run)
4. [Results](#4-results)
5. [Architecture](#5-architecture)
6. [Algorithm & Complexity](#6-algorithm--complexity)
7. [Testing](#7-testing)
8. [Error Handling](#8-error-handling)
9. [Stretch Goals](#9-stretch-goals)
10. [AI Usage](#10-ai-usage)

## 1. Problem
A read-only HTTP API (`https://d30r5p5favh3z8.cloudfront.net`) exposes:
- **users**, each with an inventory of pieces;
- **sets**, each with the pieces it needs;
- **colours**.

A **piece** is a design id (its shape, e.g. `3023`, a 1 × 2 plate) in a colour. A set lists pieces with quantities.

| # | Question |
|---|---|
| Core | Which sets can **brickfan35** build from their own inventory? |
| Stretch 1 | **landscape-artist** can't build **tropical-island** alone. Which users could they pool pieces with to build it? |
| Stretch 2 | What is the largest collection of pieces **megabuilder99** can design a custom build from, if at least 50% of the other users must each be able to build it? |
| Stretch 3 | **dr_crocodile** will substitute colours: every piece of one colour becomes one new colour, and the new colour isn't used elsewhere in the set. Which *new* sets can they build? |

## 2. Assumptions
- **A piece is design + colour.** A blue `3023` is not a red `3023`. Duplicate inventory entries for the same piece are summed.
- **Sets are judged one at a time.** "Buildable sets" means each set can be built on its own from the inventory, not all of them at once. Two sets that both need all of a user's pieces are both buildable.
- **An unknown name means "not found".** The API answers an unknown user or set name with **HTTP 403 and an HTML page**, not 404. The service treats 403 and 404 on name lookups as "not found".
- **Colour codes differ in type.** Inventories give the colour as a string (`"155"`), sets as a number (`155`). Both are normalised to `int`.
- **Stretch 1:** only the *smallest* groups of helpers are reported (size 1 before size 2, and so on), plus the exact pieces still missing.
- **Stretch 2:**
  - "At least 50% of the other users" means ⌈0.5 · n⌉ of the n users other than megabuilder99. Each of them must be able to build the **whole** collection alone; pooling between users is not allowed.
  - "Largest" means the highest **total piece count**. Counting distinct pieces instead could give a different answer.
  - The collection must come from megabuilder99's own inventory.
- **Stretch 3:**
  - A substitution maps each colour of a set to one colour, for **all** pieces of that colour (no splitting).
  - No two colours may end up the same (no merging).
  - Keeping a colour is allowed.
  - Moving onto a colour the set already uses is allowed **if that colour moves too**. This follows the example in the challenge statement: a white-walled house with a red roof and a green flag may be built with red walls, a blue roof and the same green flag. The walls take the roof's red because the roof moves too. So swaps are valid.
  - "New" sets exclude the ones already buildable without changes.
  - One valid scheme is returned per set. It is not necessarily the one with the fewest changes.

## 3. How to Run
Requirements: **Java 21** and network access to the catalogue API. The Maven wrapper downloads Maven 3.9.16 on first use; no local Maven install is needed. On Windows, use `mvnw.cmd`.

```bash
./mvnw clean package  # compile, run all 267 tests, enforce coverage, build the jar
java -jar target/BuilderCatalogue-0.0.1-SNAPSHOT.jar     # starts on http://localhost:8080
# or: ./mvnw spring-boot:run

./mvnw test -Dtest=InventoryTest                         # one test class
./mvnw test -Dtest='InventoryTest$Construction#builderMergesRepeatedPieces'   # one test method
```

> For a method inside a `@Nested` class, name the nested class (`Outer$Inner#method`). `Outer#method` matches nothing there, and Maven still reports success with 0 tests.

Then ask the four questions:
```bash
curl localhost:8080/api/users/brickfan35/buildable-sets
curl "localhost:8080/api/users/landscape-artist/collaborators?set=tropical-island"
curl "localhost:8080/api/users/megabuilder99/custom-build?threshold=0.5"
curl localhost:8080/api/users/dr_crocodile/colour-substitutions
```

Configuration (`catalogue.api.*`, bound to `CatalogueApiProperties`):

| Property | Default | Where the default is set |
|---|---|---|
| `catalogue.api.base-url` | `https://d30r5p5favh3z8.cloudfront.net` | `application.properties` |
| `catalogue.api.connect-timeout` | `5s` | `@DefaultValue` in `CatalogueApiProperties`; override in `application.properties` |
| `catalogue.api.read-timeout` | `10s` | `@DefaultValue` in `CatalogueApiProperties`; override in `application.properties` |

## 4. Results
The answers below come from the live API (checked 2026-12-07/08). Each one was also checked by a separate brute-force script that shares no code with the service.

| Question | Answer |
|---|---|
| Core: brickfan35 | **3 of 15 sets: car-wash, castaway, undersea-monster.** The closest miss, peacock-farm, is 224 pieces short. |
| Stretch 1: landscape-artist / tropical-island | 60 pieces (21 kinds) are missing. **spaceman77** alone owns all of them, and no other user does. |
| Stretch 2: megabuilder99, 50% | **423 pieces (109 kinds).** Exactly 5 of the 10 other users can build it: arts-n-bricks, captain-pieces, dr_crocodile, technical-spike, wizard13. Of the 252 possible 5-user groups, only this one reaches 423. |
| Stretch 3: dr_crocodile | **coffee-bar** is the only new set. The scheme returned is White→Tan, Tan→Light Gray, Orange→White, Brown→Red. coffee-bar has exactly 2 valid schemes, and both change all 4 colours. car-wash and lunar-module are already buildable as they are. |

Example response (stretch 3):
```json
{"username":"dr_crocodile","count":1,"sets":[{"name":"coffee-bar","setNumber":"625XX","totalPieces":450,
  "substitutions":[{"from":1,"to":2},{"from":2,"to":9},{"from":4,"to":1},{"from":8,"to":5}]}]}
```
Colours are the catalogue's colour codes (`/api/colours`): 1 White, 2 Tan, 4 Orange, 5 Red, 8 Brown, 9 Light Gray.

## 5. Architecture
Hexagonal (ports and adapters), in the package `org.work.buildercatalogue`. Dependencies point inwards only.

```
HTTP ─► adapter/in/web ─► application/port/in ─► application/service ─► domain
                                                     │
                                                     ▼
                                        application/port/out ◄── adapter/out/catalogue ─► Catalogue API
```

| Layer | Contents |
|---|---|
| `domain` | Pure Java, no framework. `Piece`, `Inventory` (an immutable multiset with `covers`, `missing`, `plus`, `min`), `User`, `BrickSet`, the result types, and one service per question: `BuildabilityCalculator`, `CollaborationFinder`, `CustomBuildPlanner`, `ColourSubstitutionFinder` (with `BipartiteMatcher`) |
| `application` | One use-case interface per question (inbound ports) and its implementation. Outbound ports: `LoadUserPort`, `LoadSetPort`. No Spring. |
| `adapter/out/catalogue` | `RestClient` HTTP client, JSON DTOs and mapper. It hides the API's quirks (403 for an unknown name, string vs. number colours). It fetches detail records in parallel on virtual threads and caches them by id. |
| `adapter/in/web` | `CatalogueController` (questions 1–3), `ColourSubstitutionController` (question 4), response records, `GlobalExceptionHandler` |
| `config` | `BeanConfig`, the only place the hexagon is wired together, and `CatalogueApiProperties` |

`ArchitectureTest` (ArchUnit, 8 rules) fails the build if a layer boundary is crossed, if domain or application code uses Spring, Jackson or Jakarta, if the two adapters depend on each other, or if there is a package cycle.

## 6. Algorithm & Complexity
Notation: S sets, U users, p distinct pieces in a set, k colours in a set, m colours a user owns.

| Question | Algorithm | Cost |
|---|---|---|
| Buildable sets | For each set, check that the inventory **covers** every (design, colour) quantity, using hash lookups on pre-summed counts. | O(S · p) |
| Collaborators | Compute the user's deficit for the set. Only users owning at least one missing piece are candidates. Try groups of size 1, 2, … and stop at the first size where some group's pooled inventory covers the deficit, so every reported group is minimal. | Exponential in the number of candidates in the worst case; trivial with 10 other users |
| Custom build | For a fixed group, the largest common collection is the element-wise **minimum** of the designer's and every member's inventory. Adding a member can only shrink it, so the optimum uses exactly k = ⌈threshold · n⌉ users. Search all C(n, k) groups exactly: C(10, 5) = 252. Above 2,000,000 groups, a greedy heuristic is used, which is valid but not guaranteed optimal. | O(C(n, k) · pieces) |
| Colour substitution | For each set colour, list the user colours that can supply that **whole** colour group. A valid scheme is a matching that gives every set colour its own colour, found with **Kuhn's augmenting-path algorithm** (bipartite matching). It tries the original colour first, so it is deterministic. | Per set O(m · p + k · E) with E ≤ k · m, instead of O(m! / (m − k)!) for trying every permutation |

**HTTP calls.** The list endpoints return only summaries, so each user or set costs one detail call:
- These calls run in parallel on virtual threads.
- The results are cached by id for the life of the process.
- A repeated question costs only the list call.

## 7. Testing
267 JUnit tests run on `./mvnw package`. All of them are deterministic: none calls the live API. The live answers were checked by hand against independent scripts (see [Results](#4-results)), not by a test.

The adapter, Spring-context and end-to-end tests are the integration layer. The end-to-end answers, pinned against a recorded snapshot, and the colour-substitution oracle act as regression tests.

| Layer | Tests | How |
|---|---|---|
| Domain | 150 | Plain unit tests, one per edge case (exact quantity, extra pieces, short by one, wrong colour, duplicates, empty inventory); parameterized tests for combinations, thresholds and colour schemes |
| Colour-substitution oracle | (1 of the 150) | 400 seeded random cases checked against a brute-force search that tries every colour mapping |
| Application | 13 | In-memory fakes of the outbound ports; checks fail-fast order (e.g. an unknown user fails before any set is loaded) |
| Catalogue API adapter | 38 | `MockRestServiceServer` with trimmed real JSON. Covers the 403 → not-found quirk, string vs. number colours and caching (each detail fetched once). A fake HTTP layer that holds fetches open checks concurrency: fetches overlap beyond the CPU count, concurrent callers share one fetch, failures (including an `Error`) are retried |
| Web adapter | 32 | MockMvc over stubbed use cases. Covers JSON shape, 404, 400 and 502 `ProblemDetail` responses (including invalid catalogue data), with no exception text leaked |
| Spring context and routes | 4 | The context starts, beans are wired, and the colour-substitution route is registered |
| End to end | 22 | The app on a random port, called over real HTTP, talking to an in-process WireMock catalogue that replays a recorded snapshot of the live API (11 users, 15 sets). Asserts the four answers, 404 on every endpoint (the 403 quirk), 400, and 502 for a catalogue error, a read timeout, a connection reset, a malformed body and invalid record data (a non-numeric colour, a negative count); also that user and set details are fetched once |
| Architecture | 8 | ArchUnit layer and dependency rules |

- **Coverage:** enforced by JaCoCo on `package` (minimum 80% lines, instructions and methods; 75% branches). Today: instructions 99.8%, branches 100%, lines 99.6%, methods 99.4% (the only uncovered code is `main`).
- **Testing the tests:** every tested area was deliberately broken at least once to prove that its tests fail. The live answers in [Results](#4-results) were checked separately against the live API with independent brute-force scripts.

## 8. Error Handling
All errors are RFC 9457 `ProblemDetail` responses (`application/problem+json`).

| Situation | Status |
|---|---|
| Unknown user or set | **404**, with a detail naming it |
| Missing `set` parameter, or `threshold` not a number | **400**, with a fixed message naming the parameter (no exception text) |
| `threshold` outside (0, 1] | **400** "threshold must be in (0, 1], was …" |
| Catalogue API error status, timeout or unreachable host | **502** "The catalogue API is unavailable". The cause is logged, not returned. |
| A catalogue record that can't be mapped (e.g. a colour that is not a number, a negative count) | **502** "The catalogue API returned invalid data". The record and cause are logged, not returned. |
| An empty answer (e.g. nothing buildable) | **200** with an empty list, not an error |

## 9. Stretch Goals
All three stretch goals are implemented. See [Results](#4-results) for the answers and [Algorithm & Complexity](#6-algorithm--complexity) for how they work.
- **Stretch 1: collaborators.** Returns the missing pieces and every minimal group of helpers.
- **Stretch 2: custom build.** Exact search over the minimal group size, with a documented greedy fallback for large catalogues. The threshold is a query parameter.
- **Stretch 3: colour substitution.** Bipartite matching. This was the hardest goal, and it got the most testing: unit tests for every rule, a 400-case brute-force oracle test, and a live check against two independent scripts.

## 10. AI Usage
Built with Claude Code. The whole setup is checked in under `.claude/` and `CLAUDE.md`:

| Piece | Where | What it configures |
|---|---|---|
| Project rules | `CLAUDE.md` | Stack, architecture and commands, plus the workflow: strict TDD (a failing test first), quality gates (`./mvnw compile`, `test`, `package`) before and after every change, no behaviour change without the owner's approval, small subtasks, and an audit file and a human review after each one |
| Agents | `.claude/agents/` | Three subagents, all on Claude Sonnet 5.5 (table below) |
| Skills | `.claude/skills/` | Six skills the agents preload: `tdd-cycle`, `solid-clean-code`, `hexagonal-architecture`, `quality-gates`, `java-testing-patterns`, `code-review-scoring` |
| Records | `.claude/plans/`, `.claude/tasks/subtasks.md`, `.claude/docs/audits/` | Plans, subtask status, one audit per subtask and `FINAL-AUDIT.md` |

| Agent | Role | Tools | Preloaded skills |
|---|---|---|---|
| `qa-tester` | Before implementation: writes the failing tests. After: regression, coverage, edge cases and a score. Edits tests only. | Read, Write, Edit, Grep, Glob, Bash | `tdd-cycle`, `java-testing-patterns`, `quality-gates`, `hexagonal-architecture` |
| `back-end-agent` | Implements one subtask: GREEN, REFACTOR, gates and the audit file | Read, Write, Edit, Grep, Glob, Bash | `tdd-cycle`, `solid-clean-code`, `hexagonal-architecture`, `quality-gates`, `java-testing-patterns` |
| `code-reviewer` | Scored review (1–10); read-only | Read, Grep, Glob, Bash | `code-review-scoring`, `solid-clean-code`, `hexagonal-architecture`, `quality-gates` |

Flow per subtask: `qa-tester` (RED) → `back-end-agent` (GREEN + REFACTOR + audit) → `code-reviewer` and `qa-tester` score it → if the average is below 9.5/10, every issue is fixed and fresh reviewers score again → human review. Agents never commit or push.
