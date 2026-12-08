# Audit 24: Status bookkeeping

- **Date:** 2026-12-08
- **Plan:** `.claude/plans/cache-and-error-fixes-plan.md`
- **Owner request:** "fix step 4". Step 4 = the stale "awaiting review" rows 10–13 in `subtasks.md`.
- **Done by:** the main session. Documentation and configuration only, so there is no RED phase.

## Changes
| File | Change |
|---|---|
| `.gitignore` | `/docs/` added (root only) for local files that are not part of the repository |
| `subtasks.md` | Rows 10–13: "awaiting review" → reviewed. The owner approved each before the next started (FINAL-AUDIT deviation 3: "the owner reviewed every subtask in person"). Row 23 marked approved. Rows for the new plan added. |
| `README.md` | Trade-off and limitation statements removed (owner decision, below) |
| `.claude/plans/cache-and-error-fixes-plan.md` | New plan for subtasks 24–28 |

## Verification
| Check | Result |
|---|---|
| `git check-ignore -v` | Only the root `docs/` folder is ignored (rule `/docs/`). `.claude/docs/audits/23-…` and `24-…` are **not** ignored. |
| Gate `./mvnw -B clean package` | Run 2026-12-08 after the doc edits: green (248 tests; no code changed) |

## Owner decision: no trade-offs in the README
Since subtask 20 the README has no trade-offs section. The owner decided to also remove the README's remaining trade-off and limitation statements:
- Error Handling: the "Bad data from the catalogue API (known limitation)" row. Subtask 26 fixes the behaviour and adds a plain 502 row.
- Algorithm & Complexity: the remark that `CollaborationFinder` accepts an unused `maxGroupSize` bound. The cell now reads "Exponential in the number of candidates in the worst case; trivial with 10 other users".

Kept, because they are specification rather than trade-off: the assumption that one valid scheme is returned, not necessarily the one with the fewest changes; the greedy fallback "valid but not guaranteed optimal" (it describes the algorithm); the permutation complexity comparison. Recorded as FINAL-AUDIT open decision 11 (resolved).

## Team review: round 1 (CLAUDE.md §15.4)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only) | 7.5 | 3 |

Fixes:
1. **`.gitignore` was too broad (must-fix).** `docs/` with no leading slash also ignored `.claude/docs/`, so every new audit would have been silently left out of commits. Now `/docs/`. This was a real defect, and the first verification (root `docs/` only) missed it.
2. **The README consequence had no owner decision recorded (must-fix).** The owner decided (above), and FINAL-AUDIT open decision 11 records it.
3. **Row 24 status and the gate line (must-fix).** Both updated.
4. **Plan points for subtasks 25 and 26.** These become requirements for those subtasks:
   - N derived from `availableProcessors` with an await timeout.
   - A failure-retry race test using the two-argument `remove(id, future)`.
   - The exception types kept after unwrapping, and interrupt handling covered.
   - CLAUDE.md "Caching and parallelism" and the Javadoc updated.
   - The bad-data catch scoped to the mapper call only, with tests that client-input `IllegalArgumentException`s (`threshold=1.5`) stay 400.

## Team review: round 2 (fresh reviewer)
| Reviewer | Score | Must-fix |
|---|---|---|
| code-reviewer (read-only; verified `git check-ignore`, README well-formed and sums to 248, FINAL-AUDIT consistent) | 9.3 | 1 (plan) |

Fixes:
1. **(must-fix)** The plan for 25 didn't name an executor. The common pool would keep the CPU-bound limit. The plan now requires the adapter's virtual-thread executor and says mapping failures are evicted too.
2. **(optional)** "`docs/`" reworded to "root `/docs/`" in the plan and `subtasks.md`.
3. **(optional)** FINAL-AUDIT now combines 01–24 and has a row 24.
4. **(optional, for the owner)** Two more README sentences were kept as specification:
   - §2 Stretch 2, "Counting distinct pieces instead could give a different answer". It explains how "largest" is measured.
   - §9, "a documented greedy fallback". It describes the algorithm.

   The owner can ask for these to move too.
5. **(optional)** FINAL-AUDIT deviation 3 and decision 7 will be refreshed when 25–27 close.

Only one reviewer is used for this docs-only subtask; no code or tests changed (`git diff --stat src` is empty).
