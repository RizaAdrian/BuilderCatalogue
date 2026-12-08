# Stretch goal 3: dr_crocodile colour substitution: plan

## Context
README (HARD stretch goal):

> **dr_crocodile** wants to expand the number of sets they can build with their current inventory and are prepared to be flexible on the colour scheme. They are happy to substitute any colour in a set as long as all the pieces of that colour are substituted, and that the new colour isn't used elsewhere in the set. […] What new sets can **dr_crocodile** build by allowing colour substitutions?

This extends the existing service (see `builder-catalogue-plan.md`). The goal was out of scope until 2026-12-08. The project owner then brought it into scope. This subtask series follows **strict TDD** with no deviation: tests first, seen to fail, then code.

## Rules, as interpreted
A **colour scheme** for a set is a mapping `f` from each colour the set uses to a colour the user will build it in.

1. **Consistent:** every piece of set colour `c` is built in `f(c)`. A colour group can't be split across two colours.
2. **Injective:** two different set colours never map to the same colour. Otherwise the new colour would be "used elsewhere in the set", and two colours would merge.
3. **Keeping a colour is allowed:** `f(c) = c` is fine. In the README example the green flag stays green.
4. **Moving onto a colour the set already uses is allowed if that colour moves too.** README example: white walls → red while the red roof → blue. Swaps such as White↔Tan are therefore valid. Rule 2 is checked on the *final* scheme, not the original one.
5. **Enough pieces:** for every (design, colour `c`) with quantity `q` in the set, the user owns at least `q` of (design, `f(c)`).
6. **"New sets"** means sets the user can build with *some* scheme but **not** with the original colours. Sets that are already buildable are excluded, because they're already answered by `buildable-sets`.
7. Each set is judged on its own, as in the core question.
8. **One scheme per set.** When several valid schemes exist, one is returned. It's deterministic, but there is no guarantee it is the one with the fewest changes (owner decision 2026-12-08: "any one valid scheme").

Because the scheme is injective, different set colours draw on different user colours. Their piece needs never compete, so rule 5 can be checked per colour group, independently.

## Algorithm: bipartite matching
For one set:
1. Group the set's requirements by colour: `c → {design → quantity}`.
2. **Candidates:** for each set colour `c`, find every user colour `u` such that the user owns, for every design in group `c`, at least the required quantity in colour `u`. These are the edges of a bipartite graph (set colours on the left, user colours on the right).
3. **Matching:** a valid scheme is a matching that covers every set colour. Find one with **Kuhn's augmenting-path algorithm**.
   - Set colours are processed in ascending order, and candidates in ascending order with the original colour tried first. This makes the result deterministic and keeps the original colours where that's easy, but it doesn't guarantee the minimum.
   - If some set colour can't be matched, the set can't be built.
4. Early exits:
   - the set is already buildable as it is: skip it (rule 6)
   - a set colour has no candidates: the set can't be built
   - the set uses more colours than the user owns: the set can't be built

**Complexity**, per set with `k` colours, `m` user colours and `p` distinct pieces:
- candidates cost O(m·p) lookups in the inventory hash map
- Kuhn's costs O(k·E), with E ≤ k·m

Live data: k ≤ 6 and m = 10, so it's trivial. It stays polynomial, unlike trying every colour permutation, which costs O(m!/(m−k)!).

## Design (hexagonal, additive only)
| Layer | New type | Notes |
|---|---|---|
| `domain/model` | `ColourSubstitution(BrickSet set, Map<Integer,Integer> scheme)` | The full scheme (set colour → colour to use), sorted. Includes kept colours. |
| `domain/service` | `BipartiteMatcher` (package-private) | Kuhn's algorithm over int-indexed adjacency lists. Single responsibility; tested alone, like `Combinations`. |
| `domain/service` | `ColourSubstitutionFinder` | `findSubstitutableSets(User, List<BrickSet>)` → sorted by set name |
| `application/port/in` | `FindColourSubstitutionsUseCase` | `findColourSubstitutions(String username)` |
| `application/service` | `ColourSubstitutionService` | Loads user and all sets through the existing ports. `UserNotFoundException` if the user is unknown. |
| `config` | `BeanConfig` | Two new `@Bean`s: the finder and the use case |
| `adapter/in/web` | `ColourSubstitutionController` (new) + records added to `CatalogueResponses` | `GET /api/users/{username}/colour-substitutions`. **Changed at subtask 17 (2026-12-08):** a separate controller instead of a 4th constructor argument on `CatalogueController`, so the existing controller and its tests stay untouched (CLAUDE.md §15.0.1, additive by default) |

Response shape:
```json
{ "username": "dr_crocodile", "count": 1,
  "sets": [ { "name": "coffee-bar", "setNumber": "…",
              "substitutions": [ { "from": 1, "to": 2 }, … ] } ] }
```
`substitutions` lists only the colours that change. Colour **names** (`/api/colours`) are not fetched: that would add a port, an API call and a cache entry for a cosmetic gain. It's recorded as a future improvement.

No existing behaviour, endpoint, port or test changes. `ArchitectureTest` must stay green unchanged.

## Expected answer (live API, 2026-12-08, independent brute-force script)
- dr_crocodile owns 2,030 pieces in 10 colours: 1, 2, 3, 4, 5, 7, 8, 9, 152, 155.
- **coffee-bar is the only new set.** It has 2 valid schemes, and both change all 4 colours:
  - White→Tan, Tan→White, Orange→Light Gray, Brown→Red
  - White→Tan, Tan→Light Gray, Orange→White, Brown→Red
- car-wash and lunar-module are already buildable without changes, so they are excluded.
- Every other set has no valid scheme.

The brute force tries every injective scheme, so it shares no algorithm with the matcher. It will be re-run in the end-to-end subtask.

## Test strategy (risks that matter)
- **Matcher:** perfect matching found; needs an augmenting path (a greedy first choice must be undone); no matching (Hall's condition violated); empty left side; more left than right; deterministic result.
- **Finder (rules 1–8):**
  - the README example (walls/roof/flag)
  - a merge is forbidden (two colours → one)
  - a split is forbidden (a group needs one colour for all of its designs)
  - a swap is allowed
  - kept colours are allowed
  - the quantity is short by one
  - already-buildable sets are excluded
  - a colour with no candidates
  - more set colours than user colours
  - an empty inventory
  - an empty set list
  - output sorted by name
  - a scheme that a greedy approach (no augmenting path) would miss
  - parameterized cases where they fit
- **Service:** happy path and unknown user, with `InMemoryCatalogue`.
- **Web:** JSON shape (only changed colours), 404 for an unknown user, an empty result.
- **End to end:** the live API gives coffee-bar with a scheme that the brute force confirms is valid.

## Verification
- Gates before and after each subtask: `./mvnw compile`, `./mvnw test`, `./mvnw package` (JaCoCo minimums).
- Flow per subtask (CLAUDE.md §15.6): qa-tester (RED) → back-end-agent (GREEN + REFACTOR + audit) → code-reviewer + qa-tester (score) → human review.
