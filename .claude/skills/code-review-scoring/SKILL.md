---
name: code-review-scoring
description: The score-based review process (1–10, approval at average ≥ 9.5) and checklist for reviewing changes in this project. Use when reviewing a diff, branch or subtask.
---

# Code Review Scoring (CLAUDE.md §15.4)

## Steps

1. Get the change: `git diff main...HEAD` (or the files/subtask you were given) plus `git status` for untracked files.
2. Read the plan (`.claude/plans/`) and the subtask's acceptance criteria (`.claude/tasks/subtasks.md`).
3. Run the quality gates (`quality-gates` skill). Failing gates cap the score at 5.
4. Go through the checklist. Verify each finding by reading the code — no speculative findings.
5. Score and report.

## Checklist

**Correctness** — does it meet the acceptance criteria? Edge cases, nulls, empty input, off-by-one, error mapping (404/400).
**TDD evidence** — is every new behaviour covered by a test that would fail without it? Tests for removed code deleted?
**SOLID / clean code** — see `solid-clean-code`. Naming prefixes (`fetch` for network), small methods, immutability, no dead code.
**Architecture** — see `hexagonal-architecture`. No inward-to-outward dependency, no Spring in domain/application.
**Javadoc** — every public/package method documented with `@param/@return/@throws` (§12.2).
**Performance** — no N+1 calls to the catalogue API, caching respected, algorithm complexity acceptable.
**Security** — no secrets, no unvalidated input reaching logic, no stack traces leaked in responses.
**Scope** — nothing beyond the task (§15.0.1). Existing behaviour unchanged unless approved.

## Scoring

| Score | Meaning |
|---|---|
| 10 | No issues |
| 9 | Minor suggestions only |
| 8 | Small issues — must fix |
| 7 | Notable issues |
| 6 | Multiple issues — rework |
| ≤5 | Major problems or failing gates |

Approval requires an **average ≥ 9.5** across reviewers. Every issue must be fixed, then all reviewers re-review.

## Report format

```
Score: X/10   Verdict: APPROVED | CHANGES REQUESTED

Quality gates: compile ✅ test ✅ package ✅ (coverage L xx% B xx%)

Findings (most severe first)
1. [blocker|major|minor] path/File.java:42 — what is wrong — why — suggested fix

What is good
- ...
```
A score without justification is invalid.
