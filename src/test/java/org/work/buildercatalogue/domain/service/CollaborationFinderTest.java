package org.work.buildercatalogue.domain.service;

import org.junit.jupiter.api.Test;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.CollaborationResult;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.Piece;
import org.work.buildercatalogue.domain.model.User;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CollaborationFinderTest {

    // Real colour codes from the catalogue API's /api/colours.
    private static final int WHITE = 1;
    private static final int RED = 5;
    private static final int BLUE = 7;

    /** Needs 4 blue 3023 and 2 red 4286. */
    private static final BrickSet ISLAND = new BrickSet("set-id", "tropical-island", "277XX", Inventory.builder()
            .add("3023", BLUE, 4)
            .add("4286", RED, 2)
            .build());

    /** Owns 2 of the 4 blue plates and none of the red: missing 2 blue 3023 and 2 red 4286. */
    private static final User ARTIST = user("landscape-artist", Inventory.builder().add("3023", BLUE, 2).build());

    private final CollaborationFinder finder = new CollaborationFinder();

    @Test
    void userWhoCanBuildAloneNeedsNoCollaborators() {
        User rich = user("rich", ISLAND.requirements());

        CollaborationResult result = finder.find(rich, ISLAND, List.of(rich, user("other", ISLAND.requirements())));

        assertThat(result.canBuildAlone()).isTrue();
        assertThat(result.missingPieces().isEmpty()).isTrue();
        assertThat(result.collaboratorGroups()).isEmpty();
    }

    @Test
    void reportsWhatTheUserIsMissing() {
        CollaborationResult result = finder.find(ARTIST, ISLAND, List.of(ARTIST));

        assertThat(result.missingPieces().asMap()).isEqualTo(Map.of(
                new Piece("3023", BLUE), 2,
                new Piece("4286", RED), 2));
    }

    @Test
    void returnsEverySingleUserWhoCoversTheDeficitAloneAndNoLargerGroups() {
        User alice = user("alice", Inventory.builder().add("3023", BLUE, 2).add("4286", RED, 2).build());
        User bob = user("bob", Inventory.builder().add("3023", BLUE, 9).add("4286", RED, 9).build());
        User carol = user("carol", Inventory.builder().add("3023", BLUE, 2).build());

        CollaborationResult result = finder.find(ARTIST, ISLAND, List.of(ARTIST, carol, bob, alice));

        assertThat(result.collaboratorGroups()).containsExactly(List.of("alice"), List.of("bob"));
    }

    @Test
    void fallsBackToPairsWhenNoSingleUserIsEnough() {
        User blueOnly = user("blue-only", Inventory.builder().add("3023", BLUE, 2).build());
        User redOnly = user("red-only", Inventory.builder().add("4286", RED, 2).build());
        User halfRed = user("half-red", Inventory.builder().add("4286", RED, 1).build());

        CollaborationResult result = finder.find(ARTIST, ISLAND, List.of(ARTIST, redOnly, halfRed, blueOnly));

        assertThat(result.collaboratorGroups()).containsExactly(List.of("blue-only", "red-only"));
    }

    @Test
    void findsTheSmallestGroupEvenWhenItNeedsThreeUsers() {
        User a = user("a", Inventory.builder().add("3023", BLUE, 2).build());
        User b = user("b", Inventory.builder().add("4286", RED, 1).build());
        User c = user("c", Inventory.builder().add("4286", RED, 1).build());

        CollaborationResult result = finder.find(ARTIST, ISLAND, List.of(ARTIST, a, b, c));

        assertThat(result.collaboratorGroups()).containsExactly(List.of("a", "b", "c"));
    }

    @Test
    void returnsNoGroupsWhenEvenEveryoneTogetherFallsShort() {
        User a = user("a", Inventory.builder().add("3023", BLUE, 1).build());
        User b = user("b", Inventory.builder().add("4286", RED, 1).build());

        CollaborationResult result = finder.find(ARTIST, ISLAND, List.of(ARTIST, a, b));

        assertThat(result.canBuildAlone()).isFalse();
        assertThat(result.collaboratorGroups()).isEmpty();
    }

    @Test
    void wrongColourDoesNotHelp() {
        User wrongColour = user("wrong-colour", Inventory.builder().add("3023", WHITE, 9).add("4286", WHITE, 9).build());

        assertThat(finder.find(ARTIST, ISLAND, List.of(ARTIST, wrongColour)).collaboratorGroups()).isEmpty();
    }

    /**
     * If the user were a candidate, their own pieces would be counted twice: the artist owns 2
     * blue plates and is short of 2 more, so pooling with themselves would look like a fix.
     */
    @Test
    void neverCountsTheUserAsTheirOwnCollaborator() {
        User redOnly = user("red-only", Inventory.builder().add("4286", RED, 2).build());

        CollaborationResult result = finder.find(ARTIST, ISLAND, List.of(ARTIST, redOnly));

        assertThat(result.collaboratorGroups()).isEmpty();
    }

    /**
     * Users holding none of the missing pieces are filtered out before the search. Otherwise
     * they would make the search slower, though they could never appear in a minimal group.
     */
    @Test
    void ignoresUsersWhoHoldNoneOfTheMissingPieces() {
        User irrelevant = user("irrelevant", Inventory.builder().add("9999", BLUE, 100).build());
        User blueOnly = user("blue-only", Inventory.builder().add("3023", BLUE, 2).build());
        User redOnly = user("red-only", Inventory.builder().add("4286", RED, 2).build());

        CollaborationResult result = finder.find(ARTIST, ISLAND, List.of(ARTIST, irrelevant, blueOnly, redOnly));

        assertThat(result.collaboratorGroups()).containsExactly(List.of("blue-only", "red-only"));
    }

    @Test
    void maxGroupSizeBoundsTheSearch() {
        User a = user("a", Inventory.builder().add("3023", BLUE, 2).build());
        User b = user("b", Inventory.builder().add("4286", RED, 1).build());
        User c = user("c", Inventory.builder().add("4286", RED, 1).build());
        List<User> everyone = List.of(ARTIST, a, b, c);

        assertThat(new CollaborationFinder(2).find(ARTIST, ISLAND, everyone).collaboratorGroups()).isEmpty();
        assertThat(new CollaborationFinder(3).find(ARTIST, ISLAND, everyone).collaboratorGroups()).hasSize(1);
    }

    @Test
    void rejectsNonPositiveMaxGroupSize() {
        assertThatThrownBy(() -> new CollaborationFinder(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxGroupSize");
    }

    private static User user(String username, Inventory inventory) {
        return new User(username + "-id", username, inventory);
    }
}
