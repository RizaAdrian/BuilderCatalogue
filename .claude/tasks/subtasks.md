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
| 10 | End-to-end and final audit | Run against the live API, cross-check brickfan35 by hand, coverage ≥ 80% lines and ≥ 75% branches. Write the combined audit. | Answers recorded in the final audit | ✅ awaiting review |
| 11 | Requirements verification | Check every README question against the live API with an independent script. No code changes. | All in-scope answers match. Audit `11-requirements-verification.md` | ✅ awaiting review |
| 12 | Error response fixes | Audit 11 observations 1–3: ProblemDetail for a missing parameter, no exception text for a bad parameter, 502 for catalogue API failures | Tests green. Audit `12-error-response-fixes.md` | ✅ awaiting review |
| 13 | Brand name removal | Rename the project to BuilderCatalogue (package, classes, pom, properties, docs); remove the brand from README, walkthrough and notes | 146 tests green. 0 text matches. Audit `13-brand-name-removal.md` | ✅ awaiting review |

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

## E2E tests and walkthrough (plan: `.claude/plans/e2e-and-walkthrough-plan.md`)

| # | Subtask | Scope | Acceptance criteria | Status |
|---|---|---|---|---|
| 20 | README §10/§11 | §10 says only how the AI tooling is configured; §11 removed; the process text and the trade-offs move into `docs/walkthrough.html` | README has 10 sections, no dangling links; §10 matches the agent files and CLAUDE.md; nothing lost. Audit `20-…`. Review avg ≥ 9.5 | ✅ reviewed (owner approved 2026-12-08; round 1 avg 9.55) |
| 21 | End-to-end tests | `@SpringBootTest(RANDOM_PORT)` against a JDK stub catalogue serving a recorded snapshot; the 4 answers and the error paths over real HTTP | All 4 answers and 404/400/502 asserted; deliberate defects caught; all tests green; coverage met. Audit `21-…`. Review avg ≥ 9.5 | ✅ reviewed (owner approved 2026-12-08; round 2 avg 9.5) |
| 22 | Walkthrough update | Q4 section and everything since Q1–Q3 in `docs/walkthrough.html` | Numbers match surefire, jacoco and FINAL-AUDIT; no brand name. Audit `22-…`. Review avg ≥ 9.5 | ✅ awaiting review (round 1 avg 9.45 → fixed; round 2 avg 9.5) |

