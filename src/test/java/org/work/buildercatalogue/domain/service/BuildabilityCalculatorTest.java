package org.work.buildercatalogue.domain.service;

import org.junit.jupiter.api.Test;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.User;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BuildabilityCalculatorTest {

    // Real colour codes from the catalogue API's /api/colours.
    private static final int WHITE = 1;
    private static final int RED = 5;
    private static final int BLUE = 7;

    private final BuildabilityCalculator calculator = new BuildabilityCalculator();

    /** The example set from README.md: 4 x 3023 blue, 2 x 4286 red, 1 x 4286 white. */
    private static final BrickSet README_SET = set("readme-set", Inventory.builder()
            .add("3023", BLUE, 4)
            .add("4286", RED, 2)
            .add("4286", WHITE, 1)
            .build());

    @Test
    void canBuildWhenInventoryHasEveryPieceInSufficientQuantity() {
        User user = user(Inventory.builder()
                .add("3023", BLUE, 4)
                .add("4286", RED, 3)
                .add("4286", WHITE, 1)
                .build());

        assertThat(calculator.canBuild(user, README_SET)).isTrue();
    }

    @Test
    void cannotBuildWhenOnePieceIsShortByOne() {
        User user = user(Inventory.builder()
                .add("3023", BLUE, 4)
                .add("4286", RED, 1)
                .add("4286", WHITE, 1)
                .build());

        assertThat(calculator.canBuild(user, README_SET)).isFalse();
    }

    @Test
    void cannotBuildWithTheRightPiecesInTheWrongColour() {
        User user = user(Inventory.builder()
                .add("3023", RED, 4)
                .add("4286", RED, 2)
                .add("4286", WHITE, 1)
                .build());

        assertThat(calculator.canBuild(user, README_SET)).isFalse();
    }

    @Test
    void buildableSetsKeepsOnlyBuildableOnesSortedByName() {
        Inventory owned = Inventory.builder().add("3023", BLUE, 5).add("4286", RED, 1).build();
        BrickSet zebra = set("zebra", Inventory.builder().add("3023", BLUE, 2).build());
        BrickSet alpha = set("alpha", Inventory.builder().add("4286", RED, 1).build());
        BrickSet tooBig = set("too-big", Inventory.builder().add("3023", BLUE, 6).build());

        List<BrickSet> result = calculator.buildableSets(user(owned), List.of(zebra, tooBig, alpha));

        assertThat(result).extracting(BrickSet::name).containsExactly("alpha", "zebra");
    }

    /**
     * The README asks which sets the user can build, so each set is judged on its own: two sets
     * that both need all of the user's pieces are both listed, even though they cannot be built
     * at the same time.
     */
    @Test
    void eachSetIsJudgedIndependentlyNotCumulatively() {
        Inventory owned = Inventory.builder().add("3023", BLUE, 4).build();
        BrickSet first = set("first", owned);
        BrickSet second = set("second", owned);

        assertThat(calculator.buildableSets(user(owned), List.of(first, second)))
                .extracting(BrickSet::name).containsExactly("first", "second");
    }

    @Test
    void userWithNoPiecesCanBuildNothing() {
        assertThat(calculator.buildableSets(user(Inventory.empty()), List.of(README_SET))).isEmpty();
    }

    @Test
    void noSetsMeansNothingToBuild() {
        assertThat(calculator.buildableSets(user(README_SET.requirements()), List.of())).isEmpty();
    }

    private static User user(Inventory inventory) {
        return new User("user-id", "brickfan35", inventory);
    }

    private static BrickSet set(String name, Inventory requirements) {
        return new BrickSet(name + "-id", name, "000XX", requirements);
    }
}
