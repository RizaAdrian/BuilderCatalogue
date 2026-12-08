package org.work.buildercatalogue.application.service;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.work.buildercatalogue.domain.exception.SetNotFoundException;
import org.work.buildercatalogue.domain.exception.UserNotFoundException;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.CollaborationResult;
import org.work.buildercatalogue.domain.model.ColourSubstitution;
import org.work.buildercatalogue.domain.model.CustomBuildResult;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.User;
import org.work.buildercatalogue.domain.service.BuildabilityCalculator;
import org.work.buildercatalogue.domain.service.CollaborationFinder;
import org.work.buildercatalogue.domain.service.ColourSubstitutionFinder;
import org.work.buildercatalogue.domain.service.CustomBuildPlanner;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The application services with in-memory ports and the real (pure) domain services.
 * No Spring context and no mocks.
 */
class ApplicationServicesTest {

    private static final int BLUE = 7;
    private static final int RED = 5;

    private static final BrickSet SMALL = set("small", Inventory.builder().add("3023", BLUE, 2).build());
    private static final BrickSet ISLAND = set("tropical-island", Inventory.builder()
            .add("3023", BLUE, 4).add("4286", RED, 2).build());

    private static final User BRICKFAN = user("brickfan35", Inventory.builder().add("3023", BLUE, 3).build());
    private static final User ARTIST = user("landscape-artist", Inventory.builder().add("3023", BLUE, 4).build());
    private static final User HELPER = user("helper", Inventory.builder().add("4286", RED, 2).build());

    private final InMemoryCatalogue catalogue = new InMemoryCatalogue(
            List.of(BRICKFAN, ARTIST, HELPER), List.of(SMALL, ISLAND));

    @Nested
    class FindBuildableSets {

        private final BuildableSetsService service =
                new BuildableSetsService(catalogue, catalogue, new BuildabilityCalculator());

        @Test
        void returnsTheSetsTheUserCanBuild() {
            assertThat(service.findBuildableSets(BRICKFAN.username())).containsExactly(SMALL);
        }

        @Test
        void unknownUserFailsFastWithoutLoadingSets() {
            assertThatThrownBy(() -> service.findBuildableSets("nobody"))
                    .isInstanceOf(UserNotFoundException.class)
                    .hasMessage("User not found: nobody");
            assertThat(catalogue.findAllSetsCalls).isZero();
        }
    }

    @Nested
    class FindColourSubstitutions {

        // BRICKFAN owns only 3023 in blue (x3): SMALL is buildable as it is, RED_SMALL only after
        // swapping red for blue, and ISLAND cannot be built in any colours.
        private final BrickSet redSmall = set("red-small", Inventory.builder().add("3023", RED, 2).build());
        private final InMemoryCatalogue substitutionCatalogue = new InMemoryCatalogue(
                List.of(BRICKFAN), List.of(SMALL, ISLAND, redSmall));
        private final ColourSubstitutionService service = new ColourSubstitutionService(
                substitutionCatalogue, substitutionCatalogue, new ColourSubstitutionFinder());

        @Test
        void returnsTheSetsBuildableOnlyThroughASubstitutionWithTheirScheme() {
            List<ColourSubstitution> result = service.findColourSubstitutions(BRICKFAN.username());

            assertThat(result).hasSize(1);
            assertThat(result.get(0).set()).isSameAs(redSmall);
            assertThat(result.get(0).scheme()).containsExactly(Map.entry(RED, BLUE));
        }

        @Test
        void excludesTheSetsTheUserCanAlreadyBuild() {
            assertThat(service.findColourSubstitutions(BRICKFAN.username()))
                    .extracting(substitution -> substitution.set().name())
                    .containsExactly("red-small");
        }

        @Test
        void returnsNothingForAUserWithAnEmptyInventory() {
            InMemoryCatalogue withEmptyUser = new InMemoryCatalogue(
                    List.of(user("empty-handed", Inventory.builder().build())), List.of(SMALL, ISLAND, redSmall));
            ColourSubstitutionService emptyUserService = new ColourSubstitutionService(
                    withEmptyUser, withEmptyUser, new ColourSubstitutionFinder());

            assertThat(emptyUserService.findColourSubstitutions("empty-handed")).isEmpty();
        }

        @Test
        void returnsNothingWhenTheCatalogueHasNoSets() {
            InMemoryCatalogue noSets = new InMemoryCatalogue(List.of(BRICKFAN), List.of());
            ColourSubstitutionService noSetsService = new ColourSubstitutionService(
                    noSets, noSets, new ColourSubstitutionFinder());

            assertThat(noSetsService.findColourSubstitutions(BRICKFAN.username())).isEmpty();
        }

        @Test
        void unknownUserFailsFastWithoutLoadingSets() {
            assertThatThrownBy(() -> service.findColourSubstitutions("nobody"))
                    .isInstanceOf(UserNotFoundException.class)
                    .hasMessage("User not found: nobody");
            assertThat(substitutionCatalogue.findAllSetsCalls).isZero();
        }
    }

    @Nested
    class FindCollaborators {

        private final CollaborationService service =
                new CollaborationService(catalogue, catalogue, new CollaborationFinder());

        @Test
        void returnsMissingPiecesAndCollaborators() {
            CollaborationResult result = service.findCollaborators(ARTIST.username(), ISLAND.name());

            assertThat(result.missingPieces()).isEqualTo(Inventory.builder().add("4286", RED, 2).build());
            assertThat(result.collaboratorGroups()).containsExactly(List.of(HELPER.username()));
        }

        @Test
        void unknownUserFailsBeforeTheSetIsLookedUp() {
            assertThatThrownBy(() -> service.findCollaborators("nobody", "no-such-set"))
                    .isInstanceOf(UserNotFoundException.class);
            assertThat(catalogue.findSetByNameCalls).isZero();
            assertThat(catalogue.findAllUsersCalls).isZero();
        }

        @Test
        void unknownSetFailsWithoutLoadingAllUsers() {
            assertThatThrownBy(() -> service.findCollaborators(ARTIST.username(), "no-such-set"))
                    .isInstanceOf(SetNotFoundException.class)
                    .hasMessage("Set not found: no-such-set");
            assertThat(catalogue.findAllUsersCalls).isZero();
        }
    }

    @Nested
    class PlanCustomBuild {

        private final CustomBuildService service = new CustomBuildService(catalogue, new CustomBuildPlanner());

        @Test
        void plansAgainstEveryOtherUser() {
            CustomBuildResult result = service.planCustomBuild(BRICKFAN.username(), 0.5);

            // Others: ARTIST (3023 blue x4) and HELPER (no blue). k = 1, best is ARTIST: 3 blue (capped by brickfan35).
            assertThat(result.pieces()).isEqualTo(Inventory.builder().add("3023", BLUE, 3).build());
            assertThat(result.usersAbleToBuild()).containsExactly(ARTIST.username());
            assertThat(result.otherUserCount()).isEqualTo(2);
        }

        @Test
        void unknownUserFailsFastWithoutLoadingAllUsers() {
            assertThatThrownBy(() -> service.planCustomBuild("nobody", 0.5))
                    .isInstanceOf(UserNotFoundException.class);
            assertThat(catalogue.findAllUsersCalls).isZero();
        }

        /**
         * Pins current behaviour: the threshold is validated by the domain planner, after the
         * whole user list has been loaded. See audit 06 for the finding.
         */
        @Test
        void invalidThresholdIsRejectedOnlyAfterUsersAreLoaded() {
            assertThatThrownBy(() -> service.planCustomBuild(BRICKFAN.username(), 2.0))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(catalogue.findAllUsersCalls).isEqualTo(1);
        }
    }

    private static User user(String username, Inventory inventory) {
        return new User(username + "-id", username, inventory);
    }

    private static BrickSet set(String name, Inventory requirements) {
        return new BrickSet(name + "-id", name, "000XX", requirements);
    }
}
