# Audit 13 — Brand Name Removal

**Date:** 2026-12-08
**Scope:** The project owner asked that the client's brand name appear nowhere in the project or the assignment. The project is renamed to **BuilderCatalogue**, which matches the branch `feature/builder-catalogue`. This is a pure rename: behaviour is unchanged.

## Changes

| Area | Before | After |
|------|--------|-------|
| Java package (main and test folders, every `package` and `import` line, Javadoc `@throws` references) | old project package | `org.work.buildercatalogue` |
| Application class and its test | `…Application`, `…ApplicationTests` with the old project name | `BuilderCatalogueApplication`, `BuilderCatalogueApplicationTests` |
| `ArchitectureTest` package strings (3) | old package | `org.work.buildercatalogue` |
| `pom.xml` `artifactId`, `name`, `description` | old project name | `BuilderCatalogue` (jar: `BuilderCatalogue-0.0.1-SNAPSHOT.jar`) |
| `application.properties` `spring.application.name` | old project name | `BuilderCatalogue` |
| `CLAUDE.md`, `.claude/` (plan, docs, audits, agents, skills) | old project and package names | new names |
| `docs/walkthrough.html` | lead sentence named the brand | "Which sets can a user build…" |
| `README.md` | the challenge's trademark paragraph named the brand | paragraph removed; the rest of the Disclaimer section is kept |
| `HR take-aways.MD` | the rule named the brand | "Don't mention the client's brand name anywhere…" |

65 text files were updated with two literal replacements, one for the project name and one for the package name. Before the replacement, a search confirmed that no absolute path contained the project folder's name.

## Verification

| Check | Result |
|-------|--------|
| Baseline before the change | ✅ 146 tests |
| `./mvnw clean package` after | ✅ 146 tests, 0 failures. JaCoCo check met. Only `BuilderCatalogue-0.0.1-SNAPSHOT.jar` is in `target/` |
| `ArchitectureTest` is not vacuous after the package change | Added a deliberate `@Component` to `domain.model.Piece`. `domainIsFrameworkFree` failed. File restored (`cmp`) and green again |
| Running jar against the live API | Started as `BuilderCatalogueApplication`. Logs show `[BuilderCatalogue]`. brickfan35 → the same 3 sets |
| Case-insensitive search of every text file and file name in the project (except `.git`) | **0 matches** |

## Not done (needs the owner)

1. **`docs/walkthrough.pdf`** is a Chrome print of `walkthrough.html` and still contains the brand name 3 times: in the lead sentence, the old test class name and the old jar name. No Chromium browser is installed here, so it could not be regenerated. Re-export it from the updated HTML, or delete it.
2. **Project folder name:** the folder on disk still has the old name. Renaming it would break this Claude Code session's working directory and its memory path. Rename it after the session, and name the public Git repository `BuilderCatalogue`.
3. **Git index:** `README.md` and `CLAUDE.md` were staged (`git add`) before this change, so the staged copies still contain the old text. Run `git add` on them again before the first commit.
4. **`HR take-aways.MD`** holds private recruiter notes. Keep it out of the public repository, e.g. with `.gitignore`.

**Status:** awaiting human review.
