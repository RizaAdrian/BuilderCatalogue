# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Configuration

| Setting | Value                                     |
|---------|-------------------------------------------|
| **Language** | Java 21                                   |
| **Build / Package Manager** | Maven                                     |
| **Backend Framework** | Spring Boot                               |
| **HTTP / JSON** | Spring `RestClient`, Jackson 3            |
| **Database** | None (the catalogue API is the only data source) |
| **Testing Framework** | JUnit 6, AssertJ, Mockito, WireMock, ArchUnit, JaCoCo |

---

## Project Overview

**Builder Catalogue Challenge**: a REST service that reads the remote catalogue API (`https://d30r5p5favh3z8.cloudfront.net`, configured as `catalogue.api.base-url`) and answers the questions in `README.md`:

| Question | Endpoint |
|----------|----------|
| Which sets can **brickfan35** build from their own inventory? | `GET /api/users/{username}/buildable-sets` |
| Which users could **landscape-artist** pool pieces with to build **tropical-island**? | `GET /api/users/{username}/collaborators?set={name}` |
| What is the largest custom build **megabuilder99** can design that ≥ 50% of the other users could complete? | `GET /api/users/{username}/custom-build?threshold=0.5` |
| What new sets can **dr_crocodile** build by substituting colours? | `GET /api/users/{username}/colour-substitutions` |

An unknown user or set returns `404`, a missing/invalid parameter (e.g. threshold outside `(0, 1]`) returns `400`, and any upstream catalogue API failure or catalogue record that can't be mapped (`InvalidCatalogueDataException`, thrown only by `CatalogueMapper`) returns `502` (all as `ProblemDetail`, mapped in `GlobalExceptionHandler`). The colour-substitution endpoint lives in its own `ColourSubstitutionController`; the other three are in `CatalogueController`.

### Architecture (hexagonal, `org.work.buildercatalogue`)

```
domain/        model (Piece, Inventory, User, BrickSet, results), service (algorithms), exception
application/   port/in (use cases), port/out (LoadUserPort, LoadSetPort), service (use-case impls)
adapter/in/    web: CatalogueController, ColourSubstitutionController, response DTOs, GlobalExceptionHandler
adapter/out/   catalogue: RestClient-based API client, DTOs, mapper, port implementation (cached)
config/        BeanConfig (all wiring), CatalogueApiProperties
```

Dependencies point inward only (`adapter` → `application` → `domain`). `domain` and `application` contain no Spring code. `ArchitectureTest` (ArchUnit) enforces both rules, plus: the web adapter uses only inbound ports, the API adapter only outbound ports, adapters don't depend on each other, ports are interfaces, and there are no package cycles.

### Non-obvious behaviour

- **Wiring is explicit.** Domain and application classes carry no annotations, so a new service or use case needs a `@Bean` in `BeanConfig`. `CatalogueApiAdapter` implements both `LoadUserPort` and `LoadSetPort`, so one cache is shared by every use case.
- **Upstream API quirks.** `/api/users` and `/api/sets` return only summaries; each full user/set needs a `by-id` call. Unknown names on `by-username`/`by-name` return `403` (an HTML page), not `404`. `CatalogueApiClient` treats both as "not found".
- **Caching and parallelism.** `CatalogueApiAdapter` fetches `by-id` calls in parallel on virtual threads and caches mapped results by id for the life of the app, with no expiry. The cache holds a `CompletableFuture` per id: the first caller fetches on its own thread with no lock held, concurrent callers wait on its future, and a failed fetch is removed so the next call retries. Never put the HTTP call back inside `computeIfAbsent`: on Java 21 that pins virtual threads (audit 25). Timeouts come from `catalogue.api.connect-timeout` (5s default) and `read-timeout` (10s).
- **Algorithms** (`domain/service`, details in the plan):
  - `CollaborationFinder`: tries group sizes 1, 2, … and stops at the first size that covers the missing pieces, so every returned group is minimal. Only users owning at least one missing piece are candidates.
  - `ColourSubstitutionFinder`: a scheme maps each set colour to one user colour, for all of that colour's pieces, and no two set colours may share a target (a swap is allowed). Candidates per colour come first; `BipartiteMatcher` (Kuhn's algorithm) then gives every set colour its own target. It returns one valid scheme per set, not necessarily the one with the fewest changes (owner decision), and excludes sets that are already buildable. Plan: `.claude/plans/colour-substitution-plan.md`.
  - `CustomBuildPlanner`: the best collection for a group is the element-wise minimum of the designer's and members' inventories. Adding members only shrinks it, so it searches every group of exactly `ceil(threshold × n)` other users. Above `DEFAULT_MAX_EXACT_COMBINATIONS` (2,000,000) it falls back to a greedy heuristic (valid, not guaranteed optimal).
- **Known limitations** are documented in Javadoc as `Known limitation (audit NN)` and point to `.claude/docs/audits/`.
- **Brute-force oracle:** `ColourSubstitutionFinderOracleTest` compares the finder with an exhaustive search over 400 seeded random cases.
- **Test doubles:** application-service tests use `InMemoryCatalogue` (`src/test/.../application/service`). Adapter tests use `MockRestServiceServer`. The web layer uses MockMvc. `CatalogueEndToEndTest` runs the app on a random port against an in-process WireMock server that replays the recorded catalogue in `src/test/resources/e2e-catalogue/` (re-record with the script in audit 21).

### Key documents

| Path | Contents |
|------|----------|
| `.claude/plans/builder-catalogue-plan.md` | Plan, verified API facts, algorithms |
| `.claude/plans/colour-substitution-plan.md` | Stretch goal 3 (colour substitution): rules, matching algorithm, design |
| `.claude/tasks/subtasks.md` | Subtasks and their status |
| `.claude/docs/builder-catalogue.md` | Project documentation, including the approved TDD deviation |
| `.claude/docs/audits/` | Per-subtask audits and `FINAL-AUDIT.md` |

---

## Commands

Run all commands from the project root with the Maven wrapper.

```bash
./mvnw compile                                  # type check
./mvnw test                                     # full test suite (JaCoCo report: target/site/jacoco/)
./mvnw test -Dtest=InventoryTest                # one test class
./mvnw test -Dtest='InventoryTest$Construction#builderMergesRepeatedPieces'  # one test method (name the @Nested class: Outer#method alone runs 0 tests and still passes)
./mvnw package                                  # build the jar and enforce coverage (>=80% lines/instructions/methods, >=75% branches)
./mvnw spring-boot:run                          # run on http://localhost:8080
curl localhost:8080/api/users/brickfan35/buildable-sets
```

No linter is configured.

---

## Table of Contents

- [Project Overview](#project-overview)
- [Commands](#commands)
- [1. Technology Selection Guidelines](#1-technology-selection-guidelines)
- [2. Naming Conventions](#2-naming-conventions)
- [7. Testing Standards](#7-testing-standards)
- [8. SOLID Principles](#8-solid-principles)
- [11. Performance Guidelines](#11-performance-guidelines)
- [12. Documentation Standards](#12-documentation-standards)
- [15. AI Agent Workflow](#15-ai-agent-workflow) - *"No Code, No Problem"*
    - [15.0 TDD-First Principle (ABSOLUTE REQUIREMENT)](#150-tdd-first-principle-absolute-requirement)
    - [15.0.1 Zero-Impact Implementation (ABSOLUTE REQUIREMENT)](#1501-zero-impact-implementation-absolute-requirement)
    - [15.4 Review Requirements (Score-Based Approval)](#154-review-requirements-score-based-approval)
    - [15.6 Project Agents and Skills](#156-project-agents-and-skills)
- [16. Claude Code Configuration](#16-claude-code-configuration)

---

## 1. Technology Selection Guidelines

### Selection Criteria

| Priority | Criteria | Description |
|----------|----------|-------------|
| 1 | **Recency** | Prefer technologies released/updated within last 3 years |
| 2 | **Active Maintenance** | Active development, regular releases, responsive maintainers |
| 3 | **Community Adoption** | Growing community, good documentation, ecosystem support |
| 4 | **Type Safety** | First-class type support |
| 5 | **Performance** | Modern optimizations (tree-shaking, lazy loading, async) |

### Technology Evaluation Checklist

Before adopting any new technology:

- [ ] **Release Date**: From the last 3 years?
- [ ] **Last Update**: Updated within last 6 months?
- [ ] **Community Activity**: Growing or stable community?
- [ ] **Type Support**: Native types or excellent definitions?
- [ ] **Bundle/Binary Size**: Optimized for production?
- [ ] **Breaking Changes**: Stable API with clear migration paths?

### Preferred Modern Stack by Language

#### Java

| Category | Preferred                                 | Avoid |
|----------|-------------------------------------------|-------|
| Runtime | JVM (Java 21)                              | Java < 17 |
| Backend | Spring Boot                               |  |
| HTTP client | Spring `RestClient` |  |
| Testing | JUnit 6, AssertJ, Mockito, WireMock, ArchUnit |  |
| Build / Package Manager | Maven                                     |  |


## 2. Naming Conventions

### 2.1 Variables and Functions

| Language | Classes/Interfaces | Variables | Constants | Methods | Packages |
|----------|--------------------|-----------|-----------|---------|----------|
| Java | `PascalCase` | `camelCase` | `SCREAMING_SNAKE` | `camelCase` | `lowercase` |

### 2.2 Function Naming Prefixes

| Prefix | Usage | Example |
|--------|-------|---------|
| `get` | Retrieve data | `getUserById()` |
| `set` | Set/assign value | `setUserName()` |
| `fetch` | API/network call | `fetchUserData()` |
| `create` | Create new entity | `createUser()` |
| `update` | Modify existing | `updateOrder()` |
| `delete` | Remove entity | `deleteRecord()` |
| `validate` | Validation logic | `validateInput()` |
| `handle` | Event handlers | `handleSubmit()` |
| `is/has/can` | Boolean checks | `isValid()`, `hasPermission()` |

### 2.3 Database Naming

| Element | Convention | Example |
|---------|------------|---------|
| Tables | `snake_case` (plural) | `users`, `order_items` |
| Columns | `snake_case` | `created_at`, `user_id` |
| Primary keys | `id` or `{table}_id` | `id`, `user_id` |
| Foreign keys | `{referenced_table}_id` | `user_id`, `order_id` |
| Indexes | `{table}_{column}_idx` | `users_email_idx` |


---

## 7. Testing Standards

### 7.1 Test-Driven Development (TDD) - MANDATORY

```
┌─────────────────────────────────────────────┐
│                TDD CYCLE                    │
│    ┌─────────┐                              │
│    │   RED   │  Write failing test          │
│    └────┬────┘                              │
│         ▼                                   │
│    ┌─────────┐                              │
│    │  GREEN  │  Write minimum code to pass  │
│    └────┬────┘                              │
│         ▼                                   │
│    ┌─────────┐                              │
│    │REFACTOR │  Improve code quality        │
│    └────┬────┘                              │
│         └──────────► Repeat                 │
└─────────────────────────────────────────────┘
```

### 7.2 Coverage Requirements

| Metric | Minimum | Target |
|--------|---------|--------|
| Statements | 80% | 90% |
| Branches | 75% | 85% |
| Functions | 80% | 90% |
| Lines | 80% | 90% |

---

## 8. SOLID Principles

### 8.1 Single Responsibility (SRP)
Each module/class should have only ONE reason to change.

### 8.2 Open/Closed (OCP)
Open for extension, closed for modification.

### 8.3 Liskov Substitution (LSP)
Subtypes must be substitutable for their base types.

### 8.4 Interface Segregation (ISP)
Clients should not depend on interfaces they don't use.

### 8.5 Dependency Inversion (DIP)
Depend on abstractions, not concretions.

| Principle | Violation Sign |
|-----------|----------------|
| **SRP** | Class/function does too many things |
| **OCP** | Adding feature requires changing existing code |
| **LSP** | Subclass throws unexpected errors |
| **ISP** | Implementing unused methods |
| **DIP** | Using `new` directly in business logic |

---

## 11. Performance Guidelines

### 11.1 Database Optimization

- Add indexes for frequently queried columns
- Avoid N+1 queries (use joins or batch loading)
- Use pagination for large datasets
- Cache frequently accessed data

---

## 12. Documentation Standards

### 12.1 Code Comments

```java
// ❌ BAD: Obvious
counter++;  // Increment counter

// ✅ GOOD: Explains why
// Use ceiling to ensure at least 1 page even for 0 items
int pageCount = Math.max(1, (int) Math.ceil((double) total / pageSize));
```

### 12.2 Function Documentation

```java
//(MANDATORY)Example:
/**
 * Calculates total price including tax.
 *
 * @param basePrice base price before tax
 * @param taxRate   tax rate as decimal (e.g., 0.1 for 10%)
 * @return total price with tax
 * @throws IllegalArgumentException if values are negative
 */
BigDecimal calculateTotal(BigDecimal basePrice, BigDecimal taxRate) {
  // ...
}
```
---

## 15. AI Agent Workflow

```
┌─────────────────────────────────────────────────────────────┐
│                                                             │
│              "NO CODE, NO PROBLEM"                          │
│                                                             │
│   The best code is no code. The best fix is prevention.     │
│   Write only what's necessary. Delete what's not.           │
│   Simplicity is the ultimate sophistication.                │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

### 15.0 TDD-First Principle (ABSOLUTE REQUIREMENT)

**TEST-DRIVEN DEVELOPMENT IS NON-NEGOTIABLE. NO EXCEPTIONS. EVER.**

```
┌─────────────────────────────────────────────────────────────┐
│  ⚠️  CRITICAL: TDD IS MANDATORY FOR ALL WORK               │
│                                                             │
│  This applies to:                                           │
│  • Every feature implementation                             │
│  • Every bug fix                                            │
│  • Every refactoring                                        │
│  • Every code change, no matter how small                   │
│  • Every agent, every task, every action                    │
│                                                             │
│  NO CODE SHALL BE WRITTEN WITHOUT A FAILING TEST FIRST      │
└─────────────────────────────────────────────────────────────┘
```

#### TDD Cycle - MUST Follow Strictly

```
┌─────────────────────────────────────────────────────────────┐
│                    STRICT TDD CYCLE                         │
│                                                             │
│    ┌─────────┐                                              │
│    │   RED   │  1. Write a failing test FIRST               │
│    │         │     - Test MUST fail before implementation   │
│    │         │     - Verify test fails for right reason     │
│    └────┬────┘                                              │
│         │                                                   │
│         ▼                                                   │
│    ┌─────────┐                                              │
│    │  GREEN  │  2. Write MINIMUM code to pass               │
│    │         │     - Only enough code to make test pass     │
│    │         │     - No extra features or "improvements"    │
│    └────┬────┘                                              │
│         │                                                   │
│         ▼                                                   │
│    ┌─────────┐                                              │
│    │REFACTOR │  3. Improve code quality                     │
│    │         │     - Clean up while tests stay green        │
│    │         │     - No new functionality in this phase     │
│    └────┬────┘                                              │
│         │                                                   │
│         └──────────► REPEAT for next requirement            │
└─────────────────────────────────────────────────────────────┘
```

#### TDD Violations - STRICTLY PROHIBITED

| Violation | Consequence |
|-----------|-------------|
| Writing implementation code before test | **REVERT immediately, start over** |
| Skipping TDD "just this once" | **NOT ALLOWED - no exceptions** |
| Writing tests after implementation | **DELETE code, write test first** |
| "The change is too small for tests" | **FALSE - ALL changes need tests** |
| "I'll add tests later" | **PROHIBITED - tests come FIRST** |
| "Tests slow me down" | **Tests SAVE time - follow TDD** |

#### TDD Checklist - EVERY Task

Before writing ANY implementation code, verify:

- [ ] **Test file exists** for the feature/fix
- [ ] **Test is written** that describes expected behavior
- [ ] **Test FAILS** (red phase confirmed)
- [ ] **Failure reason** is correct (not syntax error, etc.)

Only AFTER all above are checked:

- [ ] Write minimum implementation to pass
- [ ] All tests pass (green phase)
- [ ] Refactor if needed (tests still green)

#### TDD Workflow Integration

```
┌─────────────────────────────────────────────────────────────┐
│  FOR EVERY TASK/ACTION/CHANGE:                              │
│                                                             │
│  1. Understand the requirement                              │
│  2. WRITE TEST FIRST (describing expected behavior)         │
│  3. RUN TEST → Must FAIL (RED)                              │
│  4. Write minimum code to pass                              │
│  5. RUN TEST → Must PASS (GREEN)                            │
│  6. Refactor if needed                                      │
│  7. RUN TEST → Must still PASS                              │
│  8. REPEAT for next requirement                             │
│                                                             │
│  ⚠️  NEVER skip steps 2-3. NEVER write code without test.   │
└─────────────────────────────────────────────────────────────┘
```

**WARNING: Any agent that skips TDD will have their work REJECTED and must start over following proper TDD discipline.**

---

### 15.0.1 Zero-Impact Implementation (ABSOLUTE REQUIREMENT)

**IMPLEMENTATIONS MUST NEVER BREAK EXISTING FUNCTIONALITY. NO EXCEPTIONS.**

```
┌─────────────────────────────────────────────────────────────┐
│  ⚠️  CRITICAL: PROTECT CURRENT STATE AT ALL COSTS          │
│                                                             │
│  Every implementation MUST:                                 │
│  • Pass ALL existing tests before AND after changes         │
│  • Not modify existing behavior unless explicitly required  │
│  • Be backward compatible by default                        │
│  • Preserve all existing functionality                      │
│                                                             │
│  IF YOUR CHANGE BREAKS EXISTING TESTS → YOUR CHANGE IS WRONG│
└─────────────────────────────────────────────────────────────┘
```

#### Pre-Implementation State Verification

**BEFORE writing any code, you MUST:**

For this project, "type checking" means `mvn compile`, the test suite is `mvn test`, and the build is `mvn package`. No linter is configured, so skip the lint step until one is added.

```
┌─────────────────────────────────────────────────────────────┐
│  MANDATORY PRE-IMPLEMENTATION CHECKS                        │
│                                                             │
│  1. Run FULL test suite → All tests MUST pass               │
│  2. Run type checking → No type errors                      │
│  3. Run linting → No lint errors                            │
│  4. Run build → Build succeeds                              │
│  5. Document current state (snapshot)                       │
│                                                             │
│  ⚠️  DO NOT PROCEED if any check fails                      │
│  ⚠️  Fix existing issues FIRST before new implementation    │
└─────────────────────────────────────────────────────────────┘
```

#### Impact Analysis - MANDATORY Before Every Change

| Check | Action | Failure Response |
|-------|--------|------------------|
| **Existing Tests** | Run full test suite | Fix broken tests FIRST |
| **Type Safety** | Run typecheck | Resolve type errors FIRST |
| **Dependencies** | Identify affected modules | Map all impact points |
| **API Contracts** | Check for breaking changes | Maintain backward compatibility |
| **Database Schema** | Review migrations | Ensure non-destructive changes |

#### Zero-Impact Principles

| Principle | Description |
|-----------|-------------|
| **Additive by Default** | Add new functionality, don't modify existing |
| **Feature Flags** | Use flags for risky changes, enable gradually |
| **Backward Compatibility** | Old code must continue working |
| **Deprecate, Don't Delete** | Mark as deprecated before removal |
| **Isolated Changes** | Changes should be self-contained |

#### Post-Implementation Verification

**AFTER every implementation, you MUST:**

```
┌─────────────────────────────────────────────────────────────┐
│  MANDATORY POST-IMPLEMENTATION CHECKS                       │
│                                                             │
│  1. Run FULL test suite → All tests MUST still pass         │
│  2. Run type checking → No new type errors                  │
│  3. Run linting → No new lint errors                        │
│  4. Run build → Build still succeeds                        │
│  5. Compare with pre-implementation snapshot                │
│  6. Verify no unintended side effects                       │
│                                                             │
│  ⚠️  If ANY existing test fails → REVERT your changes       │
│  ⚠️  Your new feature is NOT worth breaking existing code   │
└─────────────────────────────────────────────────────────────┘
```

#### Handling Breaking Changes

If a breaking change is ABSOLUTELY necessary:

```
┌─────────────────────────────────────────────────────────────┐
│  BREAKING CHANGE PROTOCOL (Requires Explicit Approval)      │
│                                                             │
│  1. Document WHY the breaking change is necessary           │
│  2. Get explicit approval from project owner                │
│  3. Create migration path for affected code                 │
│  4. Update ALL affected tests                               │
│  5. Update ALL documentation                                │
│  6. Communicate change to all stakeholders                  │
│  7. Version bump (major version for breaking changes)       │
│                                                             │
│  ⚠️  NEVER make breaking changes without approval           │
└─────────────────────────────────────────────────────────────┘
```

#### Impact Violations - STRICTLY PROHIBITED

| Violation | Consequence |
|-----------|-------------|
| Breaking existing tests | **REVERT immediately** |
| Modifying existing behavior without approval | **REVERT and get approval** |
| Skipping pre-implementation checks | **STOP, run checks first** |
| Ignoring failed existing tests | **NOT ALLOWED - fix them** |
| "The old code was wrong anyway" | **NOT your decision - get approval** |
| "I improved it while I was there" | **PROHIBITED - scope creep** |

**WARNING: Any implementation that breaks existing functionality will be REJECTED. The codebase stability is paramount.**

---

### 15.1 Pre-Implementation: Codebase Exploration (MANDATORY)

**Before ANY implementation work begins, agents MUST explore and understand the codebase.**

#### Exploration Checklist

| Step | Action | Purpose |
|------|--------|---------|
| 1 | Read `.claude/docs/` | Understand project-specific patterns and archived decisions |
| 2 | Read `.claude/plans/` | Review existing plans and architectural decisions |
| 3 | Read `.claude/tech-stack.md` | Understand technology choices and constraints |
| 4 | Read `CLAUDE.md` | Understand coding standards and conventions |
| 5 | Explore relevant source files | Understand existing patterns and code structure |
| 6 | Identify dependencies | Map out what the feature will interact with |

#### Exploration Process

```
┌─────────────────────────────────────────────────────────────┐
│  PHASE 0: CODEBASE EXPLORATION (Before Implementation)      │
│                                                             │
│  1. Read project documentation                              │
│     - .claude/docs/*                                        │
│     - .claude/plans/*                                       │
│     - .claude/tech-stack.md                                 │
│     - CLAUDE.md                                             │
│                                                             │
│  2. Explore existing codebase                               │
│     - Identify similar features/patterns                    │
│     - Understand project structure                          │
│     - Map dependencies and integrations                     │
│                                                             │
│  3. Document understanding                                  │
│     - Note relevant patterns to follow                      │
│     - Identify potential impacts                            │
│     - List questions/clarifications needed                  │
│                                                             │
│  Only proceed to implementation after exploration complete  │
└─────────────────────────────────────────────────────────────┘
```

#### What to Look For

| Area | Questions to Answer |
|------|---------------------|
| **Architecture** | How is the project structured? What patterns are used? |
| **Similar Features** | Are there similar features to reference? |
| **Dependencies** | What modules/packages will this touch? |
| **Testing Patterns** | How are similar features tested? |
| **Conventions** | What naming/coding conventions are enforced? |
| **Constraints** | Are there tech stack constraints to follow? |

**WARNING: Starting implementation without exploration leads to:**
- Code that doesn't follow project patterns
- Duplicated functionality
- Integration issues
- Wasted review cycles

### 15.2 Task Planning: Breaking Down Milestones (MANDATORY)

**When creating issues/tasks for a milestone, tasks MUST be as small as possible.**

#### Task Sizing Rules

| Rule | Description |
|------|-------------|
| **Single Responsibility** | Each task does ONE thing only |
| **Atomic Changes** | Task can be completed in a single PR |
| **Clear Scope** | No ambiguity about what's included/excluded |
| **Testable** | Task has clear acceptance criteria |
| **Time-Bounded** | Ideally completable in 1-4 hours |

#### Task Breakdown Guidelines

```
┌─────────────────────────────────────────────────────────────┐
│  BAD: Large, vague tasks                                    │
│  ❌ "Implement user authentication"                         │
│  ❌ "Add API endpoints"                                     │
│  ❌ "Create dashboard page"                                 │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│  GOOD: Small, specific tasks                                │
│  ✅ "Add login form component"                              │
│  ✅ "Create /api/auth/login endpoint"                       │
│  ✅ "Add password validation schema"                        │
│  ✅ "Write unit tests for auth service"                     │
│  ✅ "Add session token storage"                             │
└─────────────────────────────────────────────────────────────┘
```

#### Benefits of Small Tasks

| Benefit | Description |
|---------|-------------|
| **Easier Review** | Small PRs are reviewed faster and more thoroughly |
| **Lower Risk** | Less code = fewer bugs, easier rollback |
| **Better Tracking** | Clear progress visibility on milestone |
| **Parallel Work** | Multiple agents can work simultaneously |
| **Faster Feedback** | Issues caught early in small increments |

#### Task Checklist Before Creating Issue

- [ ] Can this be broken down further?
- [ ] Is the scope crystal clear?
- [ ] Can it be completed in one PR?
- [ ] Are acceptance criteria specific and testable?
- [ ] Does it have a single, clear outcome?

**Rule of Thumb:** If a task description needs "and" or multiple bullet points, it should be split into separate issues.

#### Task Priority Order (MANDATORY)

**Security alerts (Dependabot, Snyk, etc.) with Critical/High severity MUST be addressed FIRST.**

| Priority | Type | Action |
|----------|------|--------|
| **P0 - CRITICAL** | Critical/High security alerts | Drop everything, fix immediately |
| **P1 - HIGH** | Medium security alerts, Production bugs | Fix within 24 hours |
| **P2 - NORMAL** | Feature work, Enhancements | Normal sprint/milestone work |
| **P3 - LOW** | Tech debt, Minor improvements | When time permits |

```
┌─────────────────────────────────────────────────────────────┐
│  SECURITY ALERT WORKFLOW                                    │
│                                                             │
│  1. Security alert detected (Dependabot/Snyk/etc.)          │
│     ↓                                                       │
│  2. Assess severity (Critical/High/Medium/Low)              │
│     ↓                                                       │
│  3. Critical/High? → STOP current work                      │
│     ↓                                                       │
│  4. Create hotfix branch immediately                        │
│     ↓                                                       │
│  5. Fix vulnerability                                       │
│     ↓                                                       │
│  6. Expedited review (can reduce to 1-2 reviews)            │
│     ↓                                                       │
│  7. Merge and deploy ASAP                                   │
└─────────────────────────────────────────────────────────────┘
```

**Security Alert Sources:**
- Dependabot (GitHub)
- Snyk
- GitLab Security Scanner
- npm audit / pnpm audit
- OWASP Dependency Check
- Custom security scanning tools

**WARNING:** Ignoring Critical/High security alerts is NEVER acceptable. These vulnerabilities can lead to:
- Data breaches
- System compromise
- Compliance violations
- Reputation damage

#### Quality Gates: NEVER Skip (MANDATORY)

**Quality gates MUST pass before ANY commit, regardless of task type.**


| Excuse | Response |
|--------|----------|
| "My change doesn't affect types" | Run typecheck anyway - you may have broken something |
| "Tests are unrelated to my work" | Run tests anyway - integration issues happen |
| "Pre-commit hooks are slow" | Wait for them - they exist for a reason |
| "I need to push urgently" | Quality is never urgent enough to skip |

**If quality gates fail:**
1. **STOP** - Do not bypass with `--no-verify` or `--skip-ci`
2. **FIX** - Address the failure, even if it's in "unrelated" code
3. **VERIFY** - Run quality gates again until they pass
4. **COMMIT** - Only then proceed with the commit

**The codebase health is everyone's responsibility. A "small" documentation change that bypasses a failing typecheck still ships broken code.**

### 15.3 Implementation Process

| Step | Agent | Action |
|------|-------|--------|
| 0 | All Agents | **Explore and understand codebase** (MANDATORY) |
| 1 | All Agents | **Run pre-implementation checks** (tests, types, lint, build) |
| 2 | - | Create feature branch |
| 3 | QA Agent | **Write FAILING tests FIRST** (TDD RED phase - MANDATORY) |
| 4 | QA Agent | **Verify tests FAIL** for the right reasons |
| 5 | Principal Agent | Write minimum code to make tests pass (TDD GREEN phase) |
| 6 | Principal Agent | Refactor while tests stay green (TDD REFACTOR phase) |
| 7 | All Agents | **Run ALL existing tests** - must ALL pass |
| 8 | - | Run quality gates (typecheck, lint, test, build) |
| 9 | - | **Verify no impact** to existing functionality |
| 10 | - | Commit and create PR |
| 11 | All Review Agents | **Team Review** - Each agent scores (1-10) + provides feedback |
| 12 | - | **Calculate average score** across all reviewers |
| 13 | - | If average < 9.5: fix ALL issues and repeat from step 11 |
| 14 | - | **APPROVED** - Ready to merge when score ≥ 9.5 |

**CRITICAL:** Steps 3-4 (TDD), Steps 7-9 (Impact Verification), and Steps 11-14 (Score ≥ 9.5) are NON-NEGOTIABLE.

### 15.4 Review Requirements (Score-Based Approval)

**PRs are approved when average team review score reaches 9.5+/10.**

```
┌─────────────────────────────────────────────────────────────┐
│  REVIEW CYCLE - ITERATE UNTIL SCORE 9.5+                    │
│                                                             │
│  ┌─────────────────┐                                        │
│  │  TEAM REVIEW    │  All agents review the PR              │
│  │  (Score 1-10)   │  Each provides score + feedback        │
│  └────────┬────────┘                                        │
│           │                                                 │
│           ▼                                                 │
│  ┌─────────────────┐                                        │
│  │ CALCULATE AVG   │  Average all agent scores              │
│  │    SCORE        │                                        │
│  └────────┬────────┘                                        │
│           │                                                 │
│           ▼                                                 │
│  ┌─────────────────┐      NO     ┌─────────────────┐        │
│  │  Score ≥ 9.5?   │────────────►│  FIX ALL ISSUES │        │
│  └────────┬────────┘             │  from feedback  │        │
│           │ YES                  └────────┬────────┘        │
│           │                               │                 │
│           ▼                               │                 │
│  ┌─────────────────┐                      │                 │
│  │    APPROVED     │◄─────────────────────┘                 │
│  │  Ready to merge │      (repeat review cycle)             │
│  └─────────────────┘                                        │
└─────────────────────────────────────────────────────────────┘
```

#### Review Scoring Criteria

| Score | Meaning | Action Required |
|-------|---------|-----------------|
| 10 | Perfect - No issues | Ready to merge |
| 9 | Excellent - Minor suggestions only | Optional improvements |
| 8 | Good - Small issues exist | Must fix before merge |
| 7 | Acceptable - Notable issues | Fix required |
| 6 | Below Standard - Multiple issues | Significant rework needed |
| ≤5 | Unacceptable - Major problems | Complete revision required |

#### Review Process

| Step | Action | Outcome |
|------|--------|---------|
| 1 | Submit PR | Team review begins |
| 2 | Each agent reviews | Provides score (1-10) + detailed feedback |
| 3 | Calculate average | Sum of scores / number of reviewers |
| 4 | If avg < 9.5 | Fix ALL issues identified by ALL reviewers |
| 5 | Re-submit for review | Repeat steps 2-4 |
| 6 | If avg ≥ 9.5 | **APPROVED** - Ready to merge |

#### Review Focus by Agent

| Agent | Review Focus | Scoring Weight |
|-------|--------------|----------------|
| Principal Agent | Code quality, architecture, security, best practices | Equal |
| QA Agent | Test coverage, test quality, edge cases, regression | Equal |
| Solution Architect | Scalability, system design, integration patterns | Equal |

#### Important Rules

- **ALL issues must be fixed** - No "will fix later" or "minor, can skip"
- **ALL reviewers must re-review** after fixes
- **Score MUST reach 9.5+** - No exceptions, no shortcuts
- **Each cycle is fresh** - Previous scores don't carry over
- **Detailed feedback required** - Scores without justification are invalid

### 15.5 Team Agent Roles

| Agent | Exploration Focus | Implementation Focus |
|-------|-------------------|----------------------|
| Principal Agent | Architecture patterns, security concerns | Code quality, security review |
| QA Agent | Testing patterns, existing test coverage | Test suite creation, regression |
| Solution Architect | System design, integrations | Scalability, architecture review |

**All agents participate in Phase 0 exploration based on their domain expertise.**

### 15.6 Project Agents and Skills

The roles in §15.5 are implemented as Claude Code subagents in `.claude/agents/`. All of them run on **Sonnet 5.5** (`claude-sonnet-5-5`). Each one preloads skills from `.claude/skills/`.

| Agent | Role (§15.5) | Use it for | Preloaded skills | Can edit |
|-------|--------------|-------------|------------------|----------|
| `back-end-agent` | Principal Agent | Implementing one subtask of an approved plan: RED → GREEN → REFACTOR, gates before/after, audit file | `tdd-cycle`, `solid-clean-code`, `hexagonal-architecture`, `quality-gates`, `java-testing-patterns` | `src/main`, `src/test`, audits |
| `qa-tester` | QA Agent | **Before** implementation: writing failing tests from acceptance criteria. **After**: regression, coverage, edge cases, QA score | `tdd-cycle`, `java-testing-patterns`, `quality-gates`, `hexagonal-architecture` | `src/test` only |
| `code-reviewer` | Principal Agent + Solution Architect (review) | Scored review (1–10) of a subtask/diff per §15.4 | `code-review-scoring`, `solid-clean-code`, `hexagonal-architecture`, `quality-gates` | Nothing (read-only) |

#### Skills

| Skill | Covers |
|-------|--------|
| `tdd-cycle` | Strict TDD loop and the evidence to report (§7.1, §15.0) |
| `solid-clean-code` | SOLID, naming prefixes, immutability, Javadoc, scope discipline (§2, §8, §12) |
| `hexagonal-architecture` | Package layout, dependency rules enforced by `ArchitectureTest`, where new code goes |
| `quality-gates` | `./mvnw compile` / `test` / `package` + JaCoCo thresholds, baseline vs. after (§15.0.1) |
| `java-testing-patterns` | Test conventions per layer, matching the existing tests |
| `code-review-scoring` | Review checklist, scoring scale, report format (§15.4) |

#### Agent flow per subtask (maps to §15.3)

```
qa-tester (RED)  →  back-end-agent (GREEN + REFACTOR + audit)
      →  code-reviewer + qa-tester (verify)  →  avg ≥ 9.5?  →  human review
```

Agents never commit or push unless explicitly told to, and stop after one subtask for human review.

---

## 16. Claude Code Configuration

### 16.1 File Location Rules

**All Claude Code files MUST be in the project root's `.claude/` folder (next to `pom.xml`):**

```
.claude/
├── plans/                  # Implementation plans
├── docs/                   # Project documentation
│   └── audits/             # Per-subtask and final audit files
├── agents/                 # Subagent definitions (see §15.6)
├── skills/                 # Skills preloaded by the agents (see §15.6)
├── tasks/                  # Task tracking
├── settings.json           # Project settings (optional)
└── commands/               # Custom slash commands (optional)
```

| Location | Status |
|----------|--------|
| `.claude/` (project root) | **REQUIRED** |
| `~/.claude/` (user home) | **PROHIBITED** |

---

## Summary Checklist

### Before Committing

- [ ] All quality gates pass (typecheck, test, build)
- [ ] No hardcoded secrets
- [ ] Error handling in place
- [ ] Tests cover new functionality

### Code Review Checklist

- [ ] Follows naming conventions
- [ ] Error handling implemented
- [ ] No type safety violations
- [ ] Database queries optimized
- [ ] Security best practices followed
- [ ] Documentation updated if needed

---

### IMPORTANT!
- Write a documentation file after the planning phase.
- Split all work into subtasks.
- Every subtask must be reviewed by a human.
- After every subtask, write an audit file for it.
- After all subtasks are done, write a full audit file that combines the subtask audits.

**End of Document**