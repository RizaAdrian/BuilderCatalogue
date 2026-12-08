# Audit 10 — End-to-end verification and coverage gate

- **Date:** 2026-12-07
- **Branch:** `feature/builder-catalogue`
- **Status:** ✅ complete, awaiting human review

## Scope
1. Enforce the CLAUDE.md §7.2 coverage minimums in the build.
2. Run the packaged app against the **live** catalogue API and record the answers.
3. Cross-check the answers independently, and check brickfan35 by hand.

## Pre-change quality gate
`./mvnw test` → ✅ exit 0.

## 1. Coverage gate (`pom.xml`)
- Added a JaCoCo `check` execution with these minimums:
  - INSTRUCTION ≥ 0.80 (statements)
  - BRANCH ≥ 0.75
  - METHOD ≥ 0.80 (functions)
  - LINE ≥ 0.80
- **Bound to `package`**, not the usual `verify`:
  - CLAUDE.md defines the build gate as `mvn package`, and `verify` comes after it, so `verify` would never be enforced by the project's own gate.
  - Binding to `test` would make targeted `-Dtest=…` runs fail on coverage.
- Verified three ways:

| Check | Result |
|---|---|
| `clean package` with the real minimums | ✅ "All coverage checks have been met." |
| LINE minimum temporarily set to 0.99 | ❌ build failed: "lines covered ratio is 0.98, but expected minimum is 0.99". `pom.xml` was restored and `diff`-checked. |
| `mvn test -Dtest=PieceTest` (one class, low coverage) | ✅ not blocked |

## 2. Live run: `java -jar target/BuilderCatalogue-0.0.1-SNAPSHOT.jar`
- Started in 0.65 s on port 8080, using the real API at `https://d30r5p5favh3z8.cloudfront.net`.

| Question | Endpoint | Answer |
|---|---|---|
| **Which sets can brickfan35 build?** | `GET /api/users/brickfan35/buildable-sets` | **car-wash, castaway, undersea-monster** (3 of 15) |
| **Who can landscape-artist collaborate with on tropical-island?** | `GET /api/users/landscape-artist/collaborators?set=tropical-island` | Missing **60 pieces (21 kinds)**. **spaceman77** alone covers all of them; no other single user does. |
| **Largest custom build megabuilder99 can design for ≥50% of the others?** | `GET /api/users/megabuilder99/custom-build?threshold=0.5` | **423 pieces (109 kinds)**, buildable by exactly **5 of 10** other users: arts-n-bricks, captain-pieces, dr_crocodile, technical-spike and wizard13 |

- The first call took 4.1 s, which includes waiting for startup (curl retry) plus cold loading of 11 users and 15 sets. Later calls, served from the cache, took 0.88 s and 0.21 s.
- **Live error paths:**
  - unknown user → 404 problem+json
  - unknown set → 404 problem+json
  - `threshold=2` → 400 problem+json
  - `threshold=half` → 400 problem+json, with detail `For input string: "half"` (audit 08, finding 1b)
  - **missing `set` → 400 in Spring Boot's default error format, not problem+json** (new, see the findings)
- **App log:** 24 lines, no errors. The only WARN is the expected missing-parameter one. Port 8080 was released after the app stopped.

## 3. Independent cross-check
- `scratchpad/scripts/crosscheck.py`, run with `python3 -I`, shares **no code** with the app.
- It downloads the raw API itself and solves each question by brute force:
  - Q1: each set against brickfan35's inventory
  - Q2: every group of size 1, 2, …
  - Q3: all C(10,5) = 252 groups, using `Counter &` (element-wise min)

| Comparison | Result |
|---|---|
| Q1 set list | ✅ identical |
| Q2 missing-piece list, entry by entry | ✅ identical (21 entries) |
| Q2 groups | ✅ identical (`[["spaceman77"]]`). Independently confirmed that spaceman77's inventory covers every missing piece. |
| Q3 piece list, entry by entry | ✅ identical (109 entries) |
| Q3 users able to build | ✅ identical (5) |
| Q3 optimum unique? | **Yes**: exactly 1 of the 252 groups reaches 423 pieces |

### brickfan35 by hand (per-set shortfall)
| Set | Pieces | Kinds short | Units short |
|---|---|---|---|
| car-wash | 650 | 0 | 0 ✅ |
| castaway | 450 | 0 | 0 ✅ |
| undersea-monster | 395 | 0 | 0 ✅ |
| peacock-farm (closest miss) | 690 | 63 | 224 |
| … 11 more | | 55–126 | 239–1,079 |

The 3 buildable sets have zero shortfall, and the nearest miss is 224 pieces short. **No borderline case** depends on an off-by-one.

## Finding (new; documented, not changed)
- **Inconsistent error format.** A missing required query parameter is answered by Boot's default handler (`{"timestamp","status","error","path"}`), while our own errors use `application/problem+json`.
- Fix: `spring.mvc.problemdetails.enabled=true`, one property. It is grouped with the error-handling decision from audit 08.

## Post-change quality gates (final state)
| Gate | Result |
|---|---|
| `./mvnw clean package` | ✅ exit 0, **139 tests**, 0 failures, **all coverage checks met**, jar built |
| Coverage | statements **98.9%**, branches **99.1%**, functions **99.3%**, lines **98.2%**. Targets: 90/85/90/90. Minimums: 80/75/80/80. |
| Doclint, all 30 main files, unfiltered | ✅ 0 warnings, 0 errors |

## Notes
- No commits made. The branch has only working-tree changes.
- Scratchpad artefacts (raw API data, scripts, logs) were not added to the project.

## Files changed
- `pom.xml` (JaCoCo `check` execution)
- `.claude/docs/builder-catalogue.md` (answers, coverage gate, deviations)
- `.claude/docs/audits/FINAL-AUDIT.md` (new)
- `.claude/tasks/subtasks.md` (status)
