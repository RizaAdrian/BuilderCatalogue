# Audit 09 — Architecture rules (ArchUnit) and `config` documentation

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
- Enforce the hexagonal boundaries with ArchUnit, so that domain and application never depend on adapters, config or frameworks.
- Complete the Javadoc for `config` and the main class. This was the last undocumented code.

## Pre-change quality gate
`./mvnw test` → ✅ exit 0.

## Dependency update
- `pom.xml`: `com.tngtech.archunit:archunit-junit5` **1.4.1 → 1.5.1** (test scope).
- 1.4.1 was pinned at the very start of the project, before the CLAUDE.md §1 recency check was being applied. Maven Central lists 1.5.1 as latest, released 2026-09-25.
- No test used ArchUnit before this subtask, so the bump can't affect existing behaviour.

## Tests added: `ArchitectureTest.java` (8 rules; analyses main classes only)
| Rule | Enforces |
|---|---|
| `layersDependInwardsOnly` | Layered: Adapters → Application → Domain. Config may access everything; nothing may access Config. |
| `domainIsFrameworkFree` | `..domain..` has no dependency on Spring, Jackson (2 or 3) or Jakarta, annotations included |
| `applicationIsFrameworkFree` | The same for `..application..`, so services are wired in `BeanConfig`, not by annotations |
| `webAdapterUsesOnlyInboundPorts` | `adapter.in` never touches service implementations or outbound ports |
| `apiAdapterUsesOnlyOutboundPorts` | `adapter.out` never touches use cases or services |
| `adaptersAreIndependent` | The `in` and `out` adapters don't depend on each other |
| `portsAreInterfaces` | Everything in `..application.port..` is an interface |
| `noPackageCycles` | No cycles between top-level packages |

## Proving the rules aren't vacuous
Each violation below was introduced on its own, using the safe procedure: 5 backups counted, a restore **and** `diff` after each one, `set -e`, and the temporary class deleted and checked.

| Violation introduced | Rule(s) that failed |
|---|---|
| V1: `@Component` on a domain service | `domainIsFrameworkFree` |
| V2: domain field typed as an application port | `layersDependInwardsOnly`, `noPackageCycles` |
| V3: `@Service` on an application service | `applicationIsFrameworkFree` |
| V4: application field typed as an outbound adapter | `layersDependInwardsOnly`, `noPackageCycles` |
| V5: controller field typed as a service implementation | `webAdapterUsesOnlyInboundPorts` |
| V6: controller field typed as the API adapter | `adaptersAreIndependent` |
| V7: API adapter field typed as a use case | `apiAdapterUsesOnlyOutboundPorts` |
| V8: concrete class `NotAPort` in `application.port.in` | `portsAreInterfaces` |

**Every one of the 8 rules failed at least once**, so none is vacuous. All files are identical to their backups, and `NotAPort.java` was removed.

## Finding (documented, not changed, per CLAUDE.md §15.0.1)
- **`catalogue.api.base-url` isn't validated.** If it is missing or blank, the app still starts, and the first request then fails with a confusing relative-URL error.
- Possible fix: `@Validated` on `CatalogueApiProperties` plus `@NotBlank` on `baseUrl`, so a bad value fails at startup. That needs `spring-boot-starter-validation`, a new dependency, which pairs naturally with audit 08's Bean Validation suggestion. **Needs your approval.**
- Documented in the record's Javadoc.

## Javadoc (CLAUDE.md §12.2)
- **`BeanConfig`:** every `@Bean` method (`@param`, `@return`), plus an explicit documented constructor because doclint flagged the implicit one.
- **`CatalogueApiProperties`:** record description, the three `@param`s with defaults, and the known limitation.
- **`BuilderCatalogueApplication`:** class doc, `main`, and an explicit documented constructor (same reason).
- **First complete check:** `javadoc -package -Xdoclint:all` over **all 30 main source files**, unfiltered: **0 warnings, 0 errors.** CLAUDE.md §12.2 is now met project-wide.
- The only non-comment changes are the two explicit empty constructors, the same pattern as subtasks 03 and 08.

## Post-change quality gates
| Gate | Result |
|---|---|
| `./mvnw clean package` (compile, test, package) | ✅ exit 0, **139 tests**, 0 failures, jar built |

## Coverage
| Scope | Before | After |
|---|---|---|
| Project total, lines | 334/340 (98.2%) | 336/342 (98.2%). The 2 new constructor lines are covered. |
| Project total, branches | 107/108 (99.1%) | 107/108 (99.1%) |

## Open decisions for the project owner (all items so far)
1. **Audits 08, 06 and 09:** add Bean Validation (`spring-boot-starter-validation`). It would validate the threshold early, validate the base URL at startup, and replace the broad IAE → 400 mapping. Also map upstream failures to 502/503.
2. **Audit 07:** move the HTTP call out of `computeIfAbsent`?
3. **Audit 05:** clamp vanishingly small thresholds to at least 1 user?
4. **Audit 04:** fix `Combinations.count` early saturation?

## Notes
- No commits made.

## Files changed
- `pom.xml` (ArchUnit 1.4.1 → 1.5.1)
- `src/test/java/org/work/buildercatalogue/ArchitectureTest.java` (new)
- `src/main/java/org/work/buildercatalogue/config/BeanConfig.java` (Javadoc plus an explicit constructor)
- `src/main/java/org/work/buildercatalogue/config/CatalogueApiProperties.java` (Javadoc only)
- `src/main/java/org/work/buildercatalogue/BuilderCatalogueApplication.java` (Javadoc plus an explicit constructor)
- `.claude/tasks/subtasks.md` (status)
