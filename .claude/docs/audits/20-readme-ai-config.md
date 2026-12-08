# Audit 20: README §10 as configuration, §11 removed

- **Date:** 2026-12-08
- **Branch:** `feature/colour-substitution` (uncommitted)
- **Done by:** the main session. Documentation only, so there is no RED phase.
- **Plan:** `.claude/plans/e2e-tests-plan.md`
- **Owner request:** "on step 10 just say how it is configured, and remove step 11"

## Changes
| File | Change |
|---|---|
| `README.md` | §10 rewritten: it now says only how the AI tooling is configured. A table covers `CLAUDE.md`, agents, skills and records; a second table gives each agent's role, tools and preloaded skills; then the flow. §11 removed and its Contents entry dropped, so the README has **10 sections**. |
| `.claude/plans/readme-plan.md` | Dated note: 10 sections now |
| `.claude/docs/audits/FINAL-AUDIT.md` | Open decision 9 notes the change |

## Verification
| Check | Result |
|---|---|
| §10 vs. `.claude/agents/*.md` frontmatter | model `claude-sonnet-5-5` for all three; tools and preloaded skills copied exactly |
| §10 vs. `CLAUDE.md` §15.6 | Roles, flow, "never commit or push", edit scopes (qa-tester tests only, code-reviewer read-only) match |
| Skills list vs. `.claude/skills/` | The 6 directories match |
| Dangling links | No `#11-…` anchor left in README; the Contents list has 10 entries |
| Brand name | Case-insensitive grep for the toy-brick brand (the same term as audit 13) over `README.md`: 0 matches. The tool and model names (Claude Code, Claude Sonnet 5.5) are intentional: README §10 describes that configuration. |

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; every §10 fact checked against the agent files, skills and CLAUDE.md) | 9.6 | none |
| qa-tester (README §1–§9 byte-identical; all anchors resolve) | 9.5 | none |
| **Average** | **9.55**: approved | |

Optional findings, fixed:
1. Name the searched brand term (cr): the Brand name row now says what was searched, and that the Claude tool and model names are intentional.

Optional, left as it is:
- The "Project rules" cell in §10 is dense (cr). Fine as is.
