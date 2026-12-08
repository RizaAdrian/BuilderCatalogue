# README §10/§11 and end-to-end tests: plan

## Context
Owner request (2026-12-08, after approving subtask 19):
> on step 10 just say how it is configured, and remove step 11. Check if we have e2e tests if not add them.

How it is read:
- **README §10 (AI Usage)** describes only **how the AI tooling is configured**: `CLAUDE.md`, the three agents, the six skills and the flow. The process story (guard-rails, review scores, deviations) is removed from the README.
- **README §11 (Trade-offs & Future Improvements)** is removed. The README then has **10 sections**. This overrides the 11-section rule in `readme-plan.md` (owner decision).
- **E2E check:** there are none. `BuilderCatalogueApplicationTests` (`@SpringBootTest`, MOCK environment) only checks wiring and route registration. Web tests are standalone MockMvc with stubbed use cases, and adapter tests use `MockRestServiceServer`. No test sends a real HTTP request through every layer to an HTTP catalogue. So e2e tests are added.

## Subtasks
| # | Subtask | Acceptance criteria |
|---|---|---|
| 20 | README §10 → configuration only; §11 removed | README has 10 sections and a correct Contents list, with no dangling links to §11. §10 matches `.claude/agents/*.md` (model, tools, skills) and `CLAUDE.md` exactly. |
| 21 | End-to-end tests | See the design below. All existing tests stay green; JaCoCo minimums met. |

Each subtask: audit file, reviewer scoring (avg ≥ 9.5), human review.

## Subtask 21 design: end-to-end tests
- **What "end to end" means here:** a real HTTP request to the app on a random port goes through controller → use case → domain → API adapter → `RestClient` and real HTTP to a **stub catalogue server**. Nothing inside the app is mocked.
- **Stub catalogue** (superseded by subtask 23, below: WireMock replaced this stub at the owner's request)**:** a JDK `com.sun.net.httpserver.HttpServer` on a random port. This adds **no new dependency**; WireMock was considered and rejected again, for the same reason as in the README. It serves a **recorded snapshot of the live catalogue** (11 users, 15 sets, list and by-id/by-name endpoints) from `src/test/resources/`. It reproduces the quirks: a 403 HTML page for unknown names, string colours in inventories and number colours in sets.
- **Wiring:** `@SpringBootTest(webEnvironment = RANDOM_PORT)` with `@DynamicPropertySource` setting `catalogue.api.base-url` to the stub. The build stays offline and deterministic.
- **Assertions:**
  - The **four real answers**, the same as README §4: brickfan35 → car-wash, castaway, undersea-monster; landscape-artist + tropical-island → spaceman77, 60 missing pieces; megabuilder99 at 0.5 → 423 pieces, 109 kinds, the 5 users; dr_crocodile → coffee-bar with 1→2, 2→9, 4→1, 8→5.
  - Error paths through the whole stack: unknown user → 404 (stub returns its 403 HTML), unknown set → 404, missing `set` → 400, `threshold=1.5` → 400, catalogue failure (stub returns 500) → 502 `ProblemDetail` with no upstream text.
  - Upstream calls are cached: a repeated request does not hit the stub again for the same `by-id`.
- **Snapshot provenance:** fetched on the date of subtask 21, recorded in the audit with the fetch script. A brand-name grep on the fixtures must find 0 matches.
- **TDD:** these tests cover behaviour that already exists, so they pass when written, as with the oracle in subtask 15. RED is shown by deliberate defects, each restored and verified with `cmp`, for example: drop the 403-as-not-found rule, map the colour wrongly, break the scheme mapping, break the cache. Each defect must make an e2e test fail.
- **Not included:** a live-API test in the suite (the build must not need the network). The live checks remain the separate scripts.

## Subtask 23: WireMock instead of the JDK stub (owner decision 2026-12-08)
Owner: "let go with the wireMock". Chosen options: **in-process WireMock library** (not a Testcontainers container), and **replace** the JDK `HttpServer` stub (not keep both).

- **Dependency:** `org.wiremock:wiremock-standalone:3.13.2`, test scope.
  - It's the shaded jar, so its Jetty and Jackson can't clash with Spring Boot 4.2's.
  - 3.13.2 (November 2025) is the latest stable release. 4.0.0 is still beta (beta.44, November 2026), so it isn't used.
  - CLAUDE.md §1 checklist: it is not "updated within 6 months", because development has moved to the 4.x line. This is recorded as a known trade-off; move to 4.0 when it is final.
- **Replace the stub:** WireMock serves the same recorded snapshot (`src/test/resources/e2e-catalogue/`).
  - The same routes: list endpoints, by-name summaries derived from the list entries, and by-id details.
  - The same quirks: unknown names and ids get 403 with the HTML page.
  - The same failure users and sets (`broken-user`, `broken-set` → 500).
  - Request counts come from WireMock's request journal instead of a hand-written counter.
  - All 16 test executions and their assertions are kept. The JDK `HttpServer` code is removed.
- **New tests, which WireMock makes easy** (behaviour that exists today, never tested end to end):
  - Timeout: a route answers after a fixed delay longer than `catalogue.api.read-timeout` (set short for this context) → 502, no upstream text.
  - Connection reset (`Fault.CONNECTION_RESET_BY_PEER`) → 502.
  - Malformed JSON body (`Fault.MALFORMED_RESPONSE_CHUNK` or invalid JSON) → 502.
- **RED:** existing behaviour, so these pass when written. RED is shown by deliberate defects, for example removing the `RestClientException` → 502 mapping, or the read-timeout setting.
- **Docs:** README §7 (end-to-end row), CLAUDE.md "Test doubles", FINAL-AUDIT. The pinning finding stays true: Jetty serves on platform threads.
