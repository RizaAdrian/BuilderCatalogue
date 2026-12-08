# Builder Catalogue Service — Documentation

## Purpose
This service answers the questions in `README.md` using the remote catalogue API:

| Question | Endpoint |
|---|---|
| Which sets can **brickfan35** build? | `GET /api/users/brickfan35/buildable-sets` |
| Who can **landscape-artist** collaborate with to build **tropical-island**? | `GET /api/users/landscape-artist/collaborators?set=tropical-island` |
| Largest piece collection **megabuilder99** can use so that ≥50% of other users could build it | `GET /api/users/megabuilder99/custom-build?threshold=0.5` |
| What new sets can **dr_crocodile** build by substituting colours? | `GET /api/users/dr_crocodile/colour-substitutions` |

## Answers (live API, 2026-12-07; answer 4: 2026-12-08)
Each answer was verified against an independent brute-force Python implementation that shares no code with the app. See audit 10.

1. **brickfan35 can build 3 of the 15 sets: car-wash, castaway and undersea-monster.**
   - Each set is judged on its own; they are not built at the same time.
   - The closest miss, peacock-farm, is 224 pieces short.
2. **landscape-artist is missing 60 pieces (21 kinds) for tropical-island.**
   - **spaceman77** alone owns all of them. No other single user does.
3. **megabuilder99 should restrict a custom build to a specific collection of 423 pieces (109 kinds).**
   - Exactly 5 of the 10 other users could build it: arts-n-bricks, captain-pieces, dr_crocodile, technical-spike and wizard13.
   - Of the 252 possible 5-user groups, only this one reaches 423, so the optimum is unique.
4. **dr_crocodile can newly build 1 set by substituting colours: coffee-bar** (450 pieces). Verified 2026-12-08 against an independent brute-force script on freshly downloaded data (audit 18).
   - Scheme returned: White→Tan, Tan→Light Gray, Orange→White, Brown→Red (colour ids 1→2, 2→9, 4→1, 8→5). All 4 colours change.
   - coffee-bar has exactly 2 valid schemes, and the other is White→Tan, Tan→White, Orange→Light Gray, Brown→Red. Both change all 4 colours, so none keeps more original colours than the other.
   - car-wash and lunar-module are already buildable as they are, so they are not "new". The other 12 sets have no valid scheme.

## Architecture
The service uses hexagonal architecture (ports & adapters). Dependencies point inwards only:

```
 HTTP ──► adapter/in/web ──► application/port/in ──► application/service ──► domain
                                                        │
                                                        ▼
                                              application/port/out ◄── adapter/out/catalogue ──► Catalogue API
```

- **domain:** pure Java. The core type is `Inventory`, an immutable multiset of `Piece(designId, colourCode)` with `covers`, `missing`, `plus` and `min`. All three answers are expressed with these four operations.
- **application:** the use-case interfaces (inbound ports) and their implementations. Services fetch data through the outbound ports (`LoadUserPort`, `LoadSetPort`) and delegate the logic to domain services.
- **adapter/out/catalogue:** HTTP client, JSON DTOs and the mapper. It hides two quirks of the API:
  - colour is a string in inventories but a number in sets; the adapter normalises both to `int`
  - an unknown name returns HTTP 403 with HTML; the adapter maps that to "not found"
- **adapter/in/web:** the REST controller, response DTOs and error mapping (404 for an unknown user or set, 400 for invalid input).
- **config:** the only place where Spring wires the hexagon together.

## Configuration
| Property | Default | Meaning |
|---|---|---|
| `catalogue.api.base-url` | `https://d30r5p5favh3z8.cloudfront.net` | Catalogue API root |
| `catalogue.api.connect-timeout` | `5s` | HTTP connect timeout |
| `catalogue.api.read-timeout` | `10s` | HTTP read timeout |

## Design decisions and trade-offs
- **Parallel fetches and caching:** list endpoints return only summaries, so each user or set needs one detail call.
  - These calls run in parallel on virtual threads.
  - Results are cached by id with no expiry. That's acceptable for this exercise; production would use a TTL cache.
- **Collaborators:** the search tries the smallest group size first, so every reported group is minimal. Users who own none of the missing pieces are filtered out.
- **Custom build:**
  - The best build for a group is the element-wise minimum of the inventories.
  - That minimum can only shrink as the group grows, so the optimum uses exactly ⌈threshold·n⌉ users.
  - Exact search costs 252 combinations today. Past a size limit, a documented greedy heuristic takes over.
- **Custom build interpretation:** "Largest collection" means the highest total piece count that megabuilder99 owns and that every member of a ≥50% group of the other users also owns.

## Quality gates
| Gate | How |
|---|---|
| Tests | 267 JUnit tests (2026-12-08): domain (including a 400-case seeded brute-force oracle), application (in-memory fakes), both adapters (MockRestServiceServer, MockMvc), Spring context and route registration, 22 end-to-end tests over real HTTP against an in-process WireMock catalogue replaying a recorded snapshot (including timeout and network faults; WireMock 3.13.2, the last stable 3.x, because 4.0 is still beta, a recorded exception to CLAUDE.md §1's "updated within 6 months"), and 8 ArchUnit rules. There were 146 before stretch goal 3. |
| Coverage | The JaCoCo `check` goal is bound to `package` and enforces the CLAUDE.md §7.2 minimums (instructions/methods/lines ≥ 80%, branches ≥ 75%). Today: instructions 99.8%, branches 100%, lines 99.6%, methods 99.4% (the only uncovered code is `main`). |
| Architecture | `ArchitectureTest` fails the build if a layer boundary is crossed, or if domain or application code uses Spring, Jackson or Jakarta |
| Documentation | `javadoc -package -Xdoclint:all` over all main sources: 5 warnings, all "use of default constructor, which does not provide a comment" (owner decision, subtask 29: the empty documented constructors were removed); otherwise clean |

## Stretch goal 3: colour substitution (done, 2026-12-08)
The owner brought dr_crocodile's goal into scope. Plan: `.claude/plans/colour-substitution-plan.md`; subtasks 14–18.
- **Rule:** a scheme maps each set colour to one colour, consistently for all of its pieces. No two set colours may map to the same colour. Keeping a colour, and moving onto a colour that itself moves (e.g. a swap), are allowed, as in the README's walls/roof example.
- **Algorithm:** bipartite matching (Kuhn's) between set colours and the user colours that can supply each whole colour group. Polynomial, unlike trying every colour permutation.
- **Output:** one valid scheme per newly buildable set (owner decision, confirmed twice on 2026-12-08). Sets already buildable as-is are excluded.
- **Expected live answer** (independent brute force): **coffee-bar** only.
- **Process:** strict TDD, no deviation. Each subtask: qa-tester wrote failing tests, back-end-agent implemented, two reviewers scored (average ≥ 9.5), and the owner approved.
- **Endpoint:** `GET /api/users/{username}/colour-substitutions`. It returns `{username, count, sets:[{name, setNumber, totalPieces, substitutions:[{from, to}]}]}` and lists only the colours that change. 404 for an unknown user, 502 if the catalogue API fails. It lives in its own `ColourSubstitutionController`, so `CatalogueController` stays untouched.
- **Tests:** a permanent seeded brute-force oracle (`ColourSubstitutionFinderOracleTest`, 400 cases) checks the matcher-based finder against an exhaustive search.
- **Limitation:** colour names (`/api/colours`) are not fetched; the response gives colour ids.

## Process deviations (recorded per CLAUDE.md)
| Rule | Deviation | Approved by |
|---|---|---|
| §15.0 TDD first | The main code was written before its tests, and tests were added afterwards, subtask by subtask. To make up for the missing RED phase, every subtask deliberately broke the code it covered and confirmed the tests failed: 54 deliberate defects and violations across subtasks 02–10, 53 caught. The 1 survivor was predicted beforehand to be an equivalent mutant (a performance-only filter, audit 04). | Project owner, 2026-12-07 |
| §16.1 plans in project `.claude/` | The first plan draft was written to `~/.claude/plans/` by the plan-mode tool. The plan of record is `.claude/plans/builder-catalogue-plan.md`. | n/a (fixed) |

## Running
```
./mvnw package          # full gate: compile, tests, coverage check, jar
./mvnw spring-boot:run  # starts on :8080
```
