# Audit 20: README §10 as configuration, §11 moved to the walkthrough

- **Date:** 2026-12-08
- **Branch:** `feature/colour-substitution` (uncommitted)
- **Done by:** the main session. Documentation only, so there is no RED phase.
- **Plan:** `.claude/plans/e2e-and-walkthrough-plan.md`
- **Owner request:** "on step 10 just say how it is configured, and remove step 11 and add them into the walkthrough.html"

## Changes
| File | Change |
|---|---|
| `README.md` | §10 rewritten: it now says only how the AI tooling is configured. A table covers `CLAUDE.md`, agents, skills and records; a second table gives each agent's role, tools and preloaded skills; then the flow, and one line pointing to the walkthrough. §11 removed and its Contents entry dropped, so the README has **10 sections**. |
| `docs/walkthrough.html` | §15 renamed "Known limitations, trade-offs and future improvements" (heading and Contents). It gains the README's old §11 as three subsections: *Deliberate trade-offs*, *Scaling to a million sets* (SQL sketch), *Next improvements*. §16 "How the work was run" gains *The process, in short* (the README's old §10 text, in the third person). An *The first ten subtasks* heading now introduces the existing table. |
| `.claude/plans/readme-plan.md` | Dated note: 10 sections now |
| `.claude/docs/audits/FINAL-AUDIT.md` | Open decision 9 notes the change |

"Them" in the request is read as both the old §10 process text and §11. §10's former content is not dropped: it moves to the walkthrough.

## Verification
| Check | Result |
|---|---|
| §10 vs. `.claude/agents/*.md` frontmatter | model `claude-sonnet-5-5` for all three; tools and preloaded skills copied exactly |
| §10 vs. `CLAUDE.md` §15.6 | Roles, flow, "never commit or push", edit scopes (qa-tester tests only, code-reviewer read-only) match |
| Skills list vs. `.claude/skills/` | The 6 directories match |
| Nothing lost | The removed README text (saved before editing) was compared line by line with the walkthrough's text: every sentence present. The only differences: "me" became "the owner", and the Error Handling link became a reference to the README section, since the walkthrough is a separate file. |
| Dangling links | No `#11-…` anchor left in README; the Contents list has 10 entries |
| HTML well-formed | Tag-balance parse of `docs/walkthrough.html`: 0 mismatches |
| Brand name | Case-insensitive grep for the toy-brick brand (the same term as audit 13) over `README.md` and `docs/walkthrough.html`: 0 matches. The tool and model names (Claude Code, Claude Sonnet 5.5) are intentional: README §10 describes that configuration. |

## Known, left for subtask 22
The walkthrough's other sections still describe the state at Q1–Q3 (139 tests, "upstream failures return 500", 10 subtasks, the cover stats). Subtask 22 brings them up to date. The moved text is already current.

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; every §10 fact checked against the agent files, skills and CLAUDE.md; moved text diffed) | 9.6 | none |
| qa-tester (diffs: README §1–§9 byte-identical, walkthrough changed only in `limits`, `process` and the renamed heading and Contents entry; 61 moved sentences checked; all anchors resolve; HTML balanced) | 9.5 | none |
| **Average** | **9.55**: approved | |

Optional findings, fixed:
1. Name the searched brand term (cr): the Brand name row now says what was searched, and that the Claude tool and model names are intentional.
2. The §15 intro said every item was a defect left deliberately unchanged (cr): one sentence added saying the new subsections are design choices and next steps.
3. Record the wording changes (qa): already listed under "Nothing lost" ("me" → "the owner"; the Error Handling link → a plain-text reference). The qa-tester also noted two layout-only changes: the "What the AI did" list is one sentence, and the guard-rails are a nested list.

Optional, left as they are:
- The "first ten subtasks" table is still only 1–10 (cr). Subtask 22 updates it.
- `docs/walkthrough.pdf` is older than the HTML (qa). Regenerate it only if the owner asks (plan, open question).
- The "Project rules" cell in §10 is dense (cr). Fine as is.
