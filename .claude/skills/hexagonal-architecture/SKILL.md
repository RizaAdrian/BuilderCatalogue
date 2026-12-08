---
name: hexagonal-architecture
description: The ports-and-adapters layout of the BuilderCatalogue codebase (org.work.buildercatalogue) and where new code belongs. Use before adding or reviewing any class in this project.
---

# Hexagonal Architecture — BuilderCatalogue

Source of truth: `.claude/plans/builder-catalogue-plan.md`. Read it before you start.

## Packages (`org.work.buildercatalogue`)

```
domain/model/          Immutable records/value objects (Piece, Inventory, User, BrickSet, ...)
domain/service/        Pure algorithms (BuildabilityCalculator, CollaborationFinder, CustomBuildPlanner)
domain/exception/      Domain exceptions (UserNotFoundException, SetNotFoundException)
application/port/in/   Use-case interfaces (one per use case)
application/port/out/  Outbound ports (LoadUserPort, LoadSetPort)
application/service/   Use-case implementations: orchestrate ports + domain services
adapter/in/web/        REST controllers, response DTOs, GlobalExceptionHandler (ProblemDetail)
adapter/out/catalogue/ HTTP client, API DTOs, mapper, port implementation
config/                Spring wiring (BeanConfig) and @ConfigurationProperties
```

## Rules (enforced by `ArchitectureTest` with ArchUnit)

- Dependencies point inward only: `adapter` → `application` → `domain`.
- `domain` and `application` have **no Spring annotations and no Spring imports**. They are wired as beans in `config/BeanConfig`.
- Adapters never call each other; the web adapter only talks to input ports.
- API DTOs never leak past the adapter: map them to domain types in `CatalogueMapper`.
- Network methods in the outbound adapter use the `fetch` prefix.

## Where does new code go?

| Need | Location | Test style |
|---|---|---|
| New business rule / algorithm | `domain/service` or a method on a `domain/model` type | Plain JUnit + AssertJ, no mocks |
| New use case | interface in `application/port/in`, implementation in `application/service` | In-memory fakes of outbound ports (see `InMemoryCatalogue`), no Spring context |
| New external data | method on an outbound port + implementation in `adapter/out` | `MockRestServiceServer` with trimmed real JSON fixtures |
| New endpoint | `adapter/in/web` | MockMvc (`@WebMvcTest`) |
| New bean | `config/BeanConfig` | covered by `BuilderCatalogueApplicationTests` |

If a change would break one of these rules, stop and report it — do not work around `ArchitectureTest`.
