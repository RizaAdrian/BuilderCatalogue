# Subtasks — Builder Catalogue

Each subtask ends with:
- the quality gates: `./mvnw compile`, `./mvnw test`, `./mvnw package`
- an audit file in `.claude/docs/audits/NN-<name>.md`
- **human review before the next subtask starts**

Because the main code already exists (an approved deviation), each subtask adds tests for existing code. It also brings that code in line with CLAUDE.md conventions: full Javadoc on every method (§12.2) and the `fetch` prefix for network calls (§2.2).

| # | Subtask | Scope | Acceptance criteria | Status |
|---|---|---|---|---|
| 01 | Baseline and tooling | Run the quality gates on the current code. Add the JaCoCo plugin for coverage. | compile, test and package pass. A coverage report is generated. | ✅ reviewed |
| 02 | `Inventory` and `Piece` | Unit tests: covers, missing, plus, min, totalCount, zero and negative counts, README example. Complete Javadoc. | Tests green. The `domain.model` package reaches 90%+ line coverage. | ✅ reviewed |
| 03 | `BuildabilityCalculator` | Unit tests: buildable, short by one, wrong colour, sorted output. Complete Javadoc. | Tests green | ✅ reviewed |
| 04 | `CollaborationFinder` and `Combinations` | Unit tests: already buildable, a single helper, only a pair works, no group possible, irrelevant users filtered out, `maxGroupSize` limit. Combination counts. | Tests green | ✅ reviewed |
| 05 | `CustomBuildPlanner` | Unit tests: an exact optimum that a naive approach would miss, threshold edge cases (invalid, 1.0, no other users), greedy fallback forced with a low limit. | Tests green | ✅ reviewed |
| 06 | Application services | Tests with in-memory fakes of `LoadUserPort` and `LoadSetPort`: happy paths, unknown user, unknown set | Tests green. No Spring context is used. | ✅ reviewed |
| 07 | Outbound adapter | Rename `get*` to `fetch*`. `MockRestServiceServer` tests with trimmed real JSON fixtures: string vs. number colour, 403 mapped to empty, caching (each detail fetched only once). | Tests green | ✅ reviewed |
| 08 | Inbound web adapter | MockMvc tests: the three endpoints' JSON, 404 for an unknown user or set, 400 for a bad threshold | Tests green | ✅ reviewed |
| 09 | Architecture rules | ArchUnit tests: domain and application do not depend on adapters, config or Spring | Tests green | ✅ reviewed |
| 10 | End-to-end and final audit | Run against the live API, cross-check brickfan35 by hand, coverage ≥ 80% lines and ≥ 75% branches. Write the combined audit. | Answers recorded in the final audit | ✅ reviewed (owner approved before work continued; status updated 2026-12-08, subtask 24) |
| 11 | Requirements verification | Check every README question against the live API with an independent script. No code changes. | All in-scope answers match. Audit `11-requirements-verification.md` | ✅ reviewed (owner approved before work continued; status updated 2026-12-08, subtask 24) |
| 12 | Error response fixes | Audit 11 observations 1–3: ProblemDetail for a missing parameter, no exception text for a bad parameter, 502 for catalogue API failures | Tests green. Audit `12-error-response-fixes.md` | ✅ reviewed (owner approved before work continued; status updated 2026-12-08, subtask 24) |
| 13 | Brand name removal | Rename the project to BuilderCatalogue (package, classes, pom, properties, docs); remove the brand from README and notes | 146 tests green. 0 text matches. Audit `13-brand-name-removal.md` | ✅ reviewed (owner approved before work continued; status updated 2026-12-08, subtask 24) |

## Stretch goal 3: colour substitution (plan: `.claude/plans/colour-substitution-plan.md`)

These subtasks are new code and follow **strict TDD**: qa-tester writes failing tests first, then back-end-agent implements. No deviation from §15.0.

| # | Subtask | Scope | Acceptance criteria | Status |
|---|---|---|---|---|
| 14 | `BipartiteMatcher` | Package-private Kuhn's matcher in `domain/service`: covers all left vertices or reports none. Deterministic. | Tests: perfect match, augmenting path needed, Hall violation, empty, more left than right, determinism. Gates green. Audit `14-bipartite-matcher.md` | ✅ reviewed (owner approved 2026-12-08; avg 9.55) |
| 15 | `ColourSubstitution` + `ColourSubstitutionFinder` | Domain record and finder (plan rules 1–8) | Tests: README example, merge forbidden, split forbidden, swap allowed, kept colour, short by one, already-buildable excluded, no candidates, empty inputs, sorted output. Gates green. Audit `15-…` | ✅ reviewed (owner approved 2026-12-08; avg 9.55) |
| 16 | Use case + service + wiring | `FindColourSubstitutionsUseCase`, `ColourSubstitutionService`, two `@Bean`s | Tests with `InMemoryCatalogue`: happy path, unknown user. `ArchitectureTest` unchanged and green. Audit `16-…` | ✅ reviewed (owner approved 2026-12-08; round 2 avg 9.5) |
| 17 | Web endpoint | `GET /api/users/{username}/colour-substitutions`, response DTO | MockMvc: JSON shape (only changed colours), 404, empty result. Audit `17-…` | ✅ reviewed (owner approved 2026-12-08; round 2 avg 9.6) |
| 18 | End to end + docs | Live API run vs. the brute-force script; update docs (README answers, project doc, CLAUDE.md scope line, FINAL-AUDIT) | coffee-bar returned with a valid scheme. Audit `18-…`, FINAL-AUDIT updated | ✅ reviewed (owner approved 2026-12-08; round 2 avg 9.7; README answers moved to the README subtask) |

## README (plan: `.claude/plans/readme-plan.md`)

| # | Subtask | Scope | Acceptance criteria | Status |
|---|---|---|---|---|
| 19 | README rewrite | Root `README.md` in the 11 sections from the recruiter's notes, including all 4 answers (moved here from subtask 18) | Every claim and number matches code, test reports and FINAL-AUDIT; commands and curl examples run; no brand name. Audit `19-readme.md`. Review avg ≥ 9.5 | ✅ reviewed (owner approved 2026-12-08; round 2 avg 9.55) |

## README §10/§11 and E2E tests (plan: `.claude/plans/e2e-tests-plan.md`)

| # | Subtask | Scope | Acceptance criteria | Status |
|---|---|---|---|---|
| 20 | README §10/§11 | §10 says only how the AI tooling is configured; §11 removed | README has 10 sections, no dangling links; §10 matches the agent files and CLAUDE.md. Audit `20-…`. Review avg ≥ 9.5 | ✅ reviewed (owner approved 2026-12-08; round 1 avg 9.55) |
| 21 | End-to-end tests | `@SpringBootTest(RANDOM_PORT)` against a JDK stub catalogue serving a recorded snapshot; the 4 answers and the error paths over real HTTP | All 4 answers and 404/400/502 asserted; deliberate defects caught; all tests green; coverage met. Audit `21-…`. Review avg ≥ 9.5 | ✅ reviewed (owner approved 2026-12-08; round 2 avg 9.5) |
| 23 | WireMock e2e stub | Replace the JDK `HttpServer` stub with in-process WireMock 3.13.2 (same snapshot, same 16 cases); add timeout, connection-reset and malformed-body → 502 tests | All old assertions kept; new tests pass; deliberate defects caught; all tests green, coverage met; docs updated. Audit `23-…`. Review avg ≥ 9.5 | ✅ reviewed (owner approved 2026-12-08; round 2 avg 9.5) |

## Cache lock, bad-data 502, review (plan: `.claude/plans/cache-and-error-fixes-plan.md`)

| # | Subtask | Scope | Acceptance criteria | Status |
|---|---|---|---|---|
| 24 | Status bookkeeping | Root `/docs/` ignored; rows 10–13 status | Audit `24-…` | ✅ reviewed (owner approved 2026-12-08) |
| 25 | Fetch outside the cache lock | `CompletableFuture` per id; no HTTP inside `computeIfAbsent` | RED test (N concurrent fetches) fails before, passes after; each id fetched once; failures not cached; all tests green. Audit `25-…`. Review avg ≥ 9.5 | ✅ reviewed (owner approved 2026-12-08) |
| 26 | Bad catalogue data → 502 | `InvalidCatalogueDataException`; handler → 502 | Malformed colour and negative count → 502 with fixed text; client input still 400; tests first. Audit `26-…`. Review avg ≥ 9.5 | ✅ reviewed (owner approved 2026-12-08) |
| 27 | Full requirements and test review | README + recruiter notes traced; live re-check; test-gap review | Findings fixed or recorded. Audit `27-…` | ✅ reviewed (owner approved 2026-12-08) |
| 28 | Final full review and retest | Whole-codebase review; full suite re-run (repeated, flakiness); live smoke | Findings fixed or recorded; all tests green. Audit `28-…` | ⏸ awaiting owner review (code-reviewer 9.3 → all findings fixed; qa-tester 10; avg 9.65) |
| 29 | Comment and test-constant cleanup | Remove filler comments (and the empty constructors that only carried them); extract usernames and endpoint paths in tests into constants | No behaviour change; same 267 tests green; coverage met. Audit `29-…` | ⏸ awaiting review |
