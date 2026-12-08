# Subtask 19: README rewrite: plan

## Context
> **Update 2026-12-08 (subtask 20, owner decision):** §10 now only says how the AI tooling is configured, and §11 moved to `docs/walkthrough.html`, so the README has 10 sections. See `e2e-and-walkthrough-plan.md`.

The root `README.md` is still the challenge statement. The recruiter's notes ask for a README with 11 sections, as the reviewers' first impression:
1. Problem
2. Assumptions
3. How to Run
4. Results
5. Architecture
6. Algorithm & Complexity
7. Testing
8. Error Handling
9. Stretch Goals
10. AI Usage
11. Trade-offs & Future Improvements

The owner chose this as subtask 19 on 2026-12-08, after closing subtask 18. Subtask 18 had moved "README answers" here.

## Rules
- **Accuracy over polish.** Every number and claim must match the code, the test reports, `FINAL-AUDIT.md` and the live answers. Reviewers cross-check it like audit 18.
- **No client brand name** anywhere (recruiter rule; audit 13).
- **The problem is restated in our own words.** The recruiter's disclaimer text is not copied.
- **Assumptions are written down explicitly**, as the recruiter notes ask:
  - a piece is design + colour
  - sets are judged one at a time
  - duplicate entries are summed
  - the API's 403 for an unknown name means "not found"
  - "largest" means total piece count
  - the colour-substitution rules
- **How to Run states the real state.** `./mvnw` is broken until `.mvn/wrapper/` is restored (FINAL-AUDIT open decision 8), so the README gives `mvn` commands and says so.
- **AI Usage is honest and factual.** It covers what the AI was used for, the guard-rails, and what was verified independently. It contains no invented first-person claims for the owner. A short placeholder marks where the owner adds what they checked personally.
- **Trade-offs cover the discussion points the recruiter lists:**
  - a million sets and the bottleneck
  - a relational schema with indexes
  - caching (no TTL; the cache lock)
  - colour names
  - fewest-changes schemes
  - validation
  - WireMock vs. `MockRestServiceServer`
  - live-API tests kept out of the suite
- **Concise.** It links to `.claude/docs/` for depth instead of repeating it.

## Out of scope
No code changes; no change to `.claude/` docs except this plan, the subtask row and audit 19.

## Verification
- Every command in "How to Run" is executed and every curl example is run against the packaged jar.
- Every number is checked against `target/surefire-reports`, `jacoco.csv` and `FINAL-AUDIT.md`.
- A grep confirms there is no brand name.
- Scored review by code-reviewer and qa-tester (≥ 9.5), then owner approval.
