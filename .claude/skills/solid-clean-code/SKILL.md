---
name: solid-clean-code
description: SOLID principles and clean-code rules for this project's Java 21 code, with the violation signs to look for. Use when designing, implementing, refactoring or reviewing Java classes.
---

# SOLID and Clean Code (CLAUDE.md §2, §8, §12)

## SOLID

| Principle | Apply it like this | Violation sign |
|---|---|---|
| **SRP** | One reason to change per class. Domain calculators compute; services orchestrate; adapters translate. | A class that both fetches data and computes a result; methods > ~20 lines doing several things. |
| **OCP** | Extend through new implementations of ports/interfaces, not by editing `switch`/`if` chains. | A new feature requires editing an unrelated, stable class. |
| **LSP** | Implementations honour the port's contract (same nullability, same exceptions, same `Optional` semantics). | An implementation throws where the interface promises `Optional.empty()`. |
| **ISP** | Small, role-specific ports (`LoadUserPort`, `LoadSetPort`), one use case per input port. | A class implements methods it does not need, or throws `UnsupportedOperationException`. |
| **DIP** | Depend on ports (interfaces). Wire concretions only in `config/BeanConfig`. | `new SomeAdapter()` or `new RestClient()` inside business logic. |

## Clean code rules

- **Naming** (§2): `PascalCase` classes, `camelCase` methods/variables, `SCREAMING_SNAKE` constants, lowercase packages. Method prefixes: `get` (retrieve in-memory data), `fetch` (network call), `create`, `update`, `delete`, `validate`, `handle`, `is/has/can` (booleans).
- **Immutability first**: prefer `record`s and `List.copyOf`/`Map.copyOf` for domain types; no setters in the domain.
- **Small functions**, one level of abstraction each. Guard clauses instead of nested `if`s.
- **No magic numbers** — use named constants.
- **Fail fast** with meaningful exceptions (`IllegalArgumentException` with a message, domain exceptions such as `UserNotFoundException`). Never swallow exceptions silently.
- **Use `Optional`** for "may be absent" return values; never return `null` from a public method.
- **No dead code, no commented-out code, no speculative generality** ("No code, no problem", §15).
- **Comments explain why, not what** (§12.1).
- **Javadoc is mandatory** on every public and package-level method (§12.2): summary, `@param`, `@return`, `@throws`.

```java
/**
 * Returns whether the user's inventory holds every piece the set needs.
 *
 * @param user the user whose inventory is checked
 * @param set  the set to build
 * @return {@code true} if every (design, colour) requirement is covered
 */
public boolean canBuild(User user, BrickSet set) { ... }
```

## Scope discipline (§15.0.1)

Do only what the task asks. Do not "improve" neighbouring code; if you spot a problem, report it instead of changing it.
