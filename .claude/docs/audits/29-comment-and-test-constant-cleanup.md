# Audit 29: Comment and test-constant cleanup

- **Date:** 2026-12-08
- **Branch:** `feature/colour-substitution` (uncommitted)
- **Owner request:** "Remove unnecessary comments (ex: /** Created by Spring. */ or similar)" and "some endpoints … can be extracted into separate variables"
- **Done by:** the main session. A refactoring with no behaviour change: the existing suite is the safety net (same tests before and after), so there is no new RED test.

## Changes
| File | Change |
|---|---|
| `BuilderCatalogueApplication`, `BeanConfig`, `BuildabilityCalculator`, `ColourSubstitutionFinder`, `GlobalExceptionHandler` | The empty constructor and its filler Javadoc ("Created by Spring.", "It holds no state…") removed. The compiler's default constructor has the same visibility, so nothing changes. |
| `CatalogueMapper`, `Combinations`, `CatalogueApiDtos`, `CatalogueResponses` | Filler Javadoc on the private constructor removed ("Static helpers only.", "Holder for … only."). The private constructors stay: they prevent instantiation. |
| `CatalogueEndToEndTest` | Catalogue paths (`CATALOGUE_USERS`, `USER_BY_ID_PREFIX`, …), app endpoints (`USERS_ENDPOINT`, `BUILDABLE_SETS`, `COLLABORATORS`, `CUSTOM_BUILD`, `COLOUR_SUBSTITUTIONS`, `SET_PARAM`, `THRESHOLD_PARAM`) and usernames/sets as constants. The "Stops the WireMock catalogue." comment removed. |
| `CatalogueControllerTest`, `ColourSubstitutionControllerTest` | URI templates (`/api/users/{username}/…`) passed to MockMvc's `get(template, vars)`; usernames, set names and the 502 detail text as constants |
| `CatalogueApiAdapterTest`, `CatalogueApiAdapterConcurrencyTest` | Catalogue API paths and usernames/sets as constants |
| `CatalogueMapperTest` | `USERNAME` constant |
| `ApplicationServicesTest` | Calls use the existing fixtures (`BRICKFAN.username()`, `ISLAND.name()`) instead of repeating the strings |

Left as literals on purpose: usernames inside JSON response bodies and fixture files (they are the recorded data), and the expected answer lists (they are the assertion).

## The usernames in tests
They are the challenge's public sample data: published in the README questions and served by the public catalogue API without authentication. They aren't personal data or secrets, so keeping them in tests is safe. They are now constants for readability, not for safety.

## Verification
| Check | Before | After |
|---|---|---|
| `./mvnw -B clean package` | 267 tests, green | 267 tests, 0 failures, 0 errors; coverage checks met |
| `javadoc -package -Xdoclint:all` (main) | 0 warnings | 5 warnings, all "use of default constructor, which does not provide a comment": the constructors removed above. Doclint isn't a build gate; the project doc is updated. |

## Review
Not yet reviewed: awaiting the owner.
