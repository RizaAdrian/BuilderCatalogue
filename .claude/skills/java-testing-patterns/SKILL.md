---
name: java-testing-patterns
description: How tests are written in this project — JUnit, AssertJ, Mockito, MockMvc, MockRestServiceServer, ArchUnit — with naming, structure and fixture conventions. Use when writing or reviewing any test.
---

# Java Testing Patterns — BuilderCatalogue

Look at the existing tests under `src/test/java/org/work/buildercatalogue/` and match them.

## Conventions

- Test class `XxxTest` in the same package as `Xxx`. Package-private class and methods, no `public`.
- Method names are behaviour sentences: `canBuildWhenInventoryHasEveryPieceInSufficientQuantity`.
- Structure each test as Arrange / Act / Assert, separated by blank lines. One behaviour per test.
- **AssertJ only** (`assertThat`, `assertThatThrownBy`, `containsExactly`, `extracting`). No JUnit `assertEquals`.
- Named constants for meaningful values (`private static final int BLUE = 7;`), small static factory helpers (`user(...)`, `set(...)`) to keep tests readable.
- `@ParameterizedTest` for the same rule over several inputs (thresholds, boundaries).
- Tests are deterministic: no real network, no `Thread.sleep`, no reliance on ordering of `HashMap`.

## By layer

| Layer | Tooling | Notes |
|---|---|---|
| Domain | Plain JUnit + AssertJ | No mocks. Use `Inventory.builder()`. |
| Application | Hand-written in-memory fakes (`InMemoryCatalogue`) | Prefer fakes over Mockito for ports; no Spring context. |
| Outbound adapter | `MockRestServiceServer` + JSON fixtures in `src/test/resources` | Cover string vs. number colour, 403 → empty, caching. |
| Web adapter | Standalone `MockMvcBuilders.standaloneSetup(...)` with lambda/fake use cases (see `CatalogueControllerTest`) | Assert status, JSON body (`jsonPath`), `ProblemDetail` for 404/400. No Spring context. |
| Architecture | ArchUnit (`ArchitectureTest`) | Add a rule when a new layering constraint appears. |
| Integration | Testcontainers / `@SpringBootTest` | Only when a real dependency must be exercised. |

## Mockito

Prefer fakes and lambdas for ports and use cases (the existing tests use none). Use Mockito only where a fake would be heavier than the test. Verify interactions only when the interaction *is* the behaviour. Never mock value objects or domain records.

## Edge-case checklist

Empty collections · zero and negative counts · boundaries (exactly enough vs. one short) · unknown ids · invalid arguments (`IllegalArgumentException`) · duplicates · ordering of results · large inputs that trigger fallbacks.
