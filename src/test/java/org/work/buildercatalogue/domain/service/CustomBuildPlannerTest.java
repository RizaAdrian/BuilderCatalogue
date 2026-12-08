package org.work.buildercatalogue.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.work.buildercatalogue.domain.model.CustomBuildResult;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.User;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomBuildPlannerTest {

    private static final int BLUE = 7;

    private final CustomBuildPlanner planner = new CustomBuildPlanner();

    /**
     * A tempting shortcut takes, for each piece, the count that half the users own: here A10
     * (u1, u2) and B8 (u3, u4), 18 pieces in all. But no single user owns A10 and B8 together,
     * so nobody could build it. The real answer comes from the best group: {u1, u2} share A10 + B1.
     */
    @Test
    void findsTheBestGroupWherePerPieceReasoningWouldFail() {
        User designer = user("designer", inv("A", 10, "B", 10));
        User u1 = user("u1", inv("A", 10, "B", 1));
        User u2 = user("u2", inv("A", 10, "B", 1));
        User u3 = user("u3", inv("B", 8));
        User u4 = user("u4", inv("B", 8));

        CustomBuildResult result = planner.plan(designer, List.of(designer, u1, u2, u3, u4), 0.5);

        assertThat(result.pieces()).isEqualTo(inv("A", 10, "B", 1));
        assertThat(result.usersAbleToBuild()).containsExactly("u1", "u2");
        assertThat(result.otherUserCount()).isEqualTo(4);
    }

    @Test
    void neverUsesPiecesTheDesignerDoesNotOwn() {
        User designer = user("designer", inv("A", 2));
        User u1 = user("u1", inv("A", 5, "B", 50));
        User u2 = user("u2", inv("A", 5, "B", 50));

        CustomBuildResult result = planner.plan(designer, List.of(designer, u1, u2), 1.0);

        assertThat(result.pieces()).isEqualTo(inv("A", 2));
    }

    @Test
    void resultIsBuildableByAtLeastTheRequiredShareOfOtherUsers() {
        List<User> others = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            others.add(user("u" + i, inv("A", i, "B", 11 - i)));
        }
        User designer = user("designer", inv("A", 10, "B", 10));
        List<User> everyone = new ArrayList<>(others);
        everyone.add(designer);

        CustomBuildResult result = planner.plan(designer, everyone, 0.5);

        assertThat(result.usersAbleToBuild()).hasSizeGreaterThanOrEqualTo(5);
        others.stream()
                .filter(u -> result.usersAbleToBuild().contains(u.username()))
                .forEach(u -> assertThat(u.inventory().covers(result.pieces())).isTrue());
    }

    @Test
    void listsEveryUserWhoCanBuildNotJustTheRequiredNumber() {
        User designer = user("designer", inv("A", 3));
        User u1 = user("u1", inv("A", 3));
        User u2 = user("u2", inv("A", 3));
        User u3 = user("u3", inv("A", 3));
        User u4 = user("u4", inv("A", 3));

        CustomBuildResult result = planner.plan(designer, List.of(designer, u1, u2, u3, u4), 0.5);

        assertThat(result.usersAbleToBuild()).containsExactly("u1", "u2", "u3", "u4");
    }

    @Test
    void thresholdOfOneRequiresEveryOtherUser() {
        User designer = user("designer", inv("A", 10, "B", 10));
        User u1 = user("u1", inv("A", 3, "B", 9));
        User u2 = user("u2", inv("A", 7, "B", 2));

        CustomBuildResult result = planner.plan(designer, List.of(designer, u1, u2), 1.0);

        assertThat(result.pieces()).isEqualTo(inv("A", 3, "B", 2));
        assertThat(result.usersAbleToBuild()).containsExactly("u1", "u2");
    }

    /** 0.5 x 3 = 1.5 users must round up to k = 2: of A1, A2, A3 the best two share A2. */
    @Test
    void requiredUserCountRoundsUp() {
        User designer = user("designer", inv("A", 10));
        List<User> three = List.of(designer, user("a", inv("A", 1)), user("b", inv("A", 2)), user("c", inv("A", 3)));

        assertThat(planner.plan(designer, three, 0.5).pieces().totalCount()).isEqualTo(2);
    }

    /**
     * In floating point 0.07 x 100 = 7.000000000000001, which a plain ceil would turn into k = 8.
     * Users own 1..100 of piece A, so the best k users share A(101 - k): A94 for the correct
     * k = 7, A93 if the noise leaked through. (C(100,7) is far above the exact-search limit, so
     * this runs the greedy path, which is optimal on this ladder.)
     */
    @Test
    void requiredUserCountToleratesFloatingPointNoise() {
        User designer = user("designer", inv("A", 100));
        List<User> hundred = new ArrayList<>(List.of(designer));
        for (int i = 1; i <= 100; i++) {
            hundred.add(user("u" + i, inv("A", i)));
        }

        assertThat(planner.plan(designer, hundred, 0.07).pieces().totalCount()).isEqualTo(94);
    }

    @Test
    void withNoOtherUsersTheWholeInventoryIsAvailable() {
        User designer = user("designer", inv("A", 4));

        CustomBuildResult result = planner.plan(designer, List.of(designer), 0.5);

        assertThat(result.pieces()).isEqualTo(designer.inventory());
        assertThat(result.usersAbleToBuild()).isEmpty();
        assertThat(result.otherUserCount()).isZero();
    }

    @ParameterizedTest(name = "threshold {0} is rejected")
    @ValueSource(doubles = {0.0, -0.5, 1.0001, Double.NaN})
    void rejectsThresholdsOutsideZeroToOne(double threshold) {
        User designer = user("designer", inv("A", 1));

        assertThatThrownBy(() -> planner.plan(designer, List.of(designer), threshold))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("threshold");
    }

    /**
     * Users own 1..10 of piece A, so dropping the user with the fewest is always strictly best and
     * greedy finds the optimum: the top five share A6. A limit of 0 forces the greedy path.
     */
    @Test
    void greedyFallbackGivesTheExactAnswerWhenEachDropIsClearlyBest() {
        User designer = user("designer", inv("A", 10));
        List<User> everyone = new ArrayList<>(List.of(designer));
        for (int i = 1; i <= 10; i++) {
            everyone.add(user("u" + i, inv("A", i)));
        }

        CustomBuildResult greedy = new CustomBuildPlanner(0).plan(designer, everyone, 0.5);

        assertThat(greedy.pieces()).isEqualTo(inv("A", 6));
        assertThat(greedy.pieces()).isEqualTo(planner.plan(designer, everyone, 0.5).pieces());
    }

    /**
     * Pins the documented limitation of the greedy heuristic. u2 and u3 share B5, so greedy
     * first drops u1, who shares nothing with them, and ends with u2 alone (6 pieces). The
     * exact search sees that u1 alone allows 10.
     */
    @Test
    void greedyFallbackIsValidButCanMissTheOptimum() {
        User designer = user("designer", inv("A", 10, "B", 5, "C", 1));
        User u1 = user("u1", inv("A", 10));
        User u2 = user("u2", inv("B", 5, "C", 1));
        User u3 = user("u3", inv("B", 5));
        List<User> everyone = List.of(designer, u1, u2, u3);
        double oneThird = 1.0 / 3;

        CustomBuildResult exact = planner.plan(designer, everyone, oneThird);
        CustomBuildResult greedy = new CustomBuildPlanner(0).plan(designer, everyone, oneThird);

        assertThat(exact.pieces().totalCount()).isEqualTo(10);
        assertThat(greedy.pieces().totalCount()).isEqualTo(6);
        assertThat(greedy.usersAbleToBuild()).isNotEmpty();
    }

    /**
     * The limit is inclusive: with exactly {@code maxExactCombinations} candidate groups the search
     * is still exact. Same users as above: 3 others, groups of 1, so C(3, 1) = 3 groups.
     */
    @Test
    void exactSearchIsUsedUpToAndIncludingTheCombinationLimit() {
        User designer = user("designer", inv("A", 10, "B", 5, "C", 1));
        List<User> everyone = List.of(designer, user("u1", inv("A", 10)),
                user("u2", inv("B", 5, "C", 1)), user("u3", inv("B", 5)));
        double oneThird = 1.0 / 3;

        assertThat(new CustomBuildPlanner(3).plan(designer, everyone, oneThird).pieces().totalCount()).isEqualTo(10);
        assertThat(new CustomBuildPlanner(2).plan(designer, everyone, oneThird).pieces().totalCount()).isEqualTo(6);
    }

    /** Pins a known edge: a threshold so small that threshold x n rounds to 0 requires no users. */
    @Test
    void vanishinglySmallThresholdRequiresNoUsers() {
        User designer = user("designer", inv("A", 4));
        User other = user("other", inv("B", 1));

        CustomBuildResult result = planner.plan(designer, List.of(designer, other), 1e-12);

        assertThat(result.pieces()).isEqualTo(designer.inventory());
        assertThat(result.usersAbleToBuild()).isEmpty();
    }

    private static User user(String username, Inventory inventory) {
        return new User(username + "-id", username, inventory);
    }

    /** Builds an inventory of blue pieces from alternating design ids and counts. */
    private static Inventory inv(Object... designAndCount) {
        Inventory.Builder builder = Inventory.builder();
        for (int i = 0; i < designAndCount.length; i += 2) {
            builder.add((String) designAndCount[i], BLUE, (Integer) designAndCount[i + 1]);
        }
        return builder.build();
    }
}
