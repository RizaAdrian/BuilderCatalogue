# README §10/§11, end-to-end tests and walkthrough update: plan

## Context
Owner request (2026-12-08, after approving subtask 19):
> on step 10 just say how it is configured, and remove step 11 and add them into the walkthrough.html. Check if we have e2e tests if not add them. then add everything in the walkthrough.html

How it is read:
- **README §10 (AI Usage)** describes only **how the AI tooling is configured**: `CLAUDE.md`, the three agents, the six skills and the flow. The process story (guard-rails, review scores, deviations) moves to the walkthrough.
- **README §11 (Trade-offs & Future Improvements)** is removed and moved to the walkthrough. The README then has **10 sections**. This overrides the 11-section rule in `readme-plan.md` (owner decision).
- **E2E check:** there are none. `BuilderCatalogueApplicationTests` (`@SpringBootTest`, MOCK environment) only checks wiring and route registration. Web tests are standalone MockMvc with stubbed use cases, and adapter tests use `MockRestServiceServer`. No test sends a real HTTP request through every layer to an HTTP catalogue. So e2e tests are added.
- **Walkthrough:** `docs/walkthrough.html` covers Q1–Q3 only. It is brought up to date with everything since: stretch goal 3, the e2e tests, the restored wrapper, the AI configuration, and the moved README content.

## Subtasks
| # | Subtask | Acceptance criteria |
|---|---|---|
| 20 | README §10 → configuration only; §11 removed; both moved into the walkthrough | README has 10 sections and a correct Contents list, with no dangling links to §11. §10 matches `.claude/agents/*.md` (model, tools, skills) and `CLAUDE.md` exactly. Walkthrough: §15 "Known limitations" gains the trade-offs, the million-set SQL sketch and the next improvements; §16 "How the work was run" gains the process text. Nothing is lost (diff check). |
| 21 | End-to-end tests | See the design below. All existing tests stay green; JaCoCo minimums met. |
| 22 | Walkthrough: everything since Q1–Q3 | A Q4 colour-substitution section; answers, stats and test counts updated; the e2e tests, the oracle, the wrapper and subtasks 14–22 in testing, quality and process; review questions on Q4. Every number matches the surefire reports, jacoco.csv and FINAL-AUDIT. No brand name. |

Each subtask: audit file, reviewer scoring (avg ≥ 9.5), human review.

## Subtask 21 design: end-to-end tests
- **What "end to end" means here:** a real HTTP request to the app on a random port goes through controller → use case → domain → API adapter → `RestClient` and real HTTP to a **stub catalogue server**. Nothing inside the app is mocked.
- **Stub catalogue:** a JDK `com.sun.net.httpserver.HttpServer` on a random port. This adds **no new dependency**; WireMock was considered and rejected again, for the same reason as in the README. It serves a **recorded snapshot of the live catalogue** (11 users, 15 sets, list and by-id/by-name endpoints) from `src/test/resources/`. It reproduces the quirks: a 403 HTML page for unknown names, string colours in inventories and number colours in sets.
- **Wiring:** `@SpringBootTest(webEnvironment = RANDOM_PORT)` with `@DynamicPropertySource` setting `catalogue.api.base-url` to the stub. The build stays offline and deterministic.
- **Assertions:**
  - The **four real answers**, the same as README §4: brickfan35 → car-wash, castaway, undersea-monster; landscape-artist + tropical-island → spaceman77, 60 missing pieces; megabuilder99 at 0.5 → 423 pieces, 109 kinds, the 5 users; dr_crocodile → coffee-bar with 1→2, 2→9, 4→1, 8→5.
  - Error paths through the whole stack: unknown user → 404 (stub returns its 403 HTML), unknown set → 404, missing `set` → 400, `threshold=1.5` → 400, catalogue failure (stub returns 500) → 502 `ProblemDetail` with no upstream text.
  - Upstream calls are cached: a repeated request does not hit the stub again for the same `by-id`.
- **Snapshot provenance:** fetched on the date of subtask 21, recorded in the audit with the fetch script. A brand-name grep on the fixtures must find 0 matches.
- **TDD:** these tests cover behaviour that already exists, so they pass when written, as with the oracle in subtask 15. RED is shown by deliberate defects, each restored and verified with `cmp`, for example: drop the 403-as-not-found rule, map the colour wrongly, break the scheme mapping, break the cache. Each defect must make an e2e test fail.
- **Not included:** a live-API test in the suite (the build must not need the network). The live checks remain the separate scripts.

## Open question for subtask 22
`docs/walkthrough.pdf` is a printout of the HTML and contains brand mentions (FINAL-AUDIT open decision 6). Regenerate it from the updated HTML only if the owner asks.
