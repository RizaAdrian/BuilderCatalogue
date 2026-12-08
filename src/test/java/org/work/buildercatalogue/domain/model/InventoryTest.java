package org.work.buildercatalogue.domain.model;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InventoryTest {

    // Real colour codes from the catalogue API's /api/colours.
    private static final int WHITE = 1;
    private static final int RED = 5;
    private static final int BLUE = 7;

    /** The example set from README.md: 4 x 3023 blue, 2 x 4286 red, 1 x 4286 white. */
    private static final Inventory README_SET = Inventory.builder()
            .add("3023", BLUE, 4)
            .add("4286", RED, 2)
            .add("4286", WHITE, 1)
            .build();

    @Nested
    class Construction {

        @Test
        void builderMergesRepeatedPieces() {
            Inventory inventory = Inventory.builder()
                    .add("3023", BLUE, 2)
                    .add(new Piece("3023", BLUE), 3)
                    .build();

            assertThat(inventory.count(new Piece("3023", BLUE))).isEqualTo(5);
        }

        @Test
        void zeroCountsAreDropped() {
            Inventory inventory = Inventory.builder().add("3023", BLUE, 0).build();

            assertThat(inventory.isEmpty()).isTrue();
            assertThat(inventory.asMap()).isEmpty();
        }

        @Test
        void builderRejectsNegativeCounts() {
            assertThatThrownBy(() -> Inventory.builder().add("3023", BLUE, -1))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Negative count");
        }

        @Test
        void ofRejectsNegativeCounts() {
            assertThatThrownBy(() -> Inventory.of(Map.of(new Piece("3023", BLUE), -1)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Negative count");
        }

        @Test
        void ofCopiesItsInputSoLaterChangesDoNotLeakIn() {
            Map<Piece, Integer> source = new HashMap<>();
            source.put(new Piece("3023", BLUE), 2);
            Inventory inventory = Inventory.of(source);

            source.put(new Piece("3023", BLUE), 99);

            assertThat(inventory.count(new Piece("3023", BLUE))).isEqualTo(2);
        }

        @Test
        void asMapIsUnmodifiable() {
            assertThatThrownBy(() -> README_SET.asMap().put(new Piece("1", 1), 1))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void asMapIsSortedByDesignThenColour() {
            assertThat(List.copyOf(README_SET.asMap().keySet())).containsExactly(
                    new Piece("3023", BLUE),
                    new Piece("4286", WHITE),
                    new Piece("4286", RED));
        }

        @Test
        void emptyInventoriesAreEqualHoweverBuilt() {
            assertThat(Inventory.builder().build())
                    .isEqualTo(Inventory.empty())
                    .isEqualTo(Inventory.of(Map.of()));
        }
    }

    @Nested
    class Queries {

        @Test
        void countIsZeroForAbsentPiece() {
            assertThat(README_SET.count(new Piece("9999", RED))).isZero();
        }

        @Test
        void totalCountSumsAllQuantities() {
            assertThat(README_SET.totalCount()).isEqualTo(7);
            assertThat(Inventory.empty().totalCount()).isZero();
        }
    }

    @Nested
    class Covers {

        @Test
        void trueWhenEveryPieceIsPresentInSufficientQuantity() {
            Inventory owned = Inventory.builder()
                    .add("3023", BLUE, 10)
                    .add("4286", RED, 2)
                    .add("4286", WHITE, 1)
                    .add("9999", RED, 3)
                    .build();

            assertThat(owned.covers(README_SET)).isTrue();
        }

        @Test
        void trueForExactQuantities() {
            assertThat(README_SET.covers(README_SET)).isTrue();
        }

        @Test
        void falseWhenOnePieceIsShortByOne() {
            Inventory owned = Inventory.builder()
                    .add("3023", BLUE, 3)
                    .add("4286", RED, 2)
                    .add("4286", WHITE, 1)
                    .build();

            assertThat(owned.covers(README_SET)).isFalse();
        }

        @Test
        void falseWhenRightDesignIsInWrongColour() {
            Inventory wrongColour = Inventory.builder()
                    .add("3023", RED, 4)
                    .add("4286", RED, 2)
                    .add("4286", WHITE, 1)
                    .build();

            assertThat(wrongColour.covers(README_SET)).isFalse();
        }

        @Test
        void anythingCoversTheEmptyInventory() {
            assertThat(Inventory.empty().covers(Inventory.empty())).isTrue();
            assertThat(README_SET.covers(Inventory.empty())).isTrue();
        }
    }

    @Nested
    class Missing {

        @Test
        void returnsOnlyPositiveDeficits() {
            Inventory owned = Inventory.builder()
                    .add("3023", BLUE, 1)
                    .add("4286", RED, 5)
                    .build();

            assertThat(owned.missing(README_SET).asMap()).isEqualTo(Map.of(
                    new Piece("3023", BLUE), 3,
                    new Piece("4286", WHITE), 1));
        }

        @Test
        void isEmptyExactlyWhenCovered() {
            assertThat(README_SET.missing(README_SET).isEmpty()).isTrue();
            assertThat(Inventory.empty().missing(README_SET)).isEqualTo(README_SET);
        }
    }

    @Nested
    class Plus {

        @Test
        void addsCountsAndKeepsPiecesFromBothSides() {
            Inventory a = Inventory.builder().add("3023", BLUE, 2).build();
            Inventory b = Inventory.builder().add("3023", BLUE, 3).add("4286", RED, 1).build();

            assertThat(a.plus(b)).isEqualTo(Inventory.builder()
                    .add("3023", BLUE, 5)
                    .add("4286", RED, 1)
                    .build());
        }

        @Test
        void doesNotModifyOperands() {
            Inventory a = Inventory.builder().add("3023", BLUE, 2).build();

            a.plus(a);

            assertThat(a.count(new Piece("3023", BLUE))).isEqualTo(2);
        }

        @Test
        void pooledInventoriesCanCoverWhatNeitherCoversAlone() {
            Inventory first = Inventory.builder().add("3023", BLUE, 4).add("4286", RED, 1).build();
            Inventory second = Inventory.builder().add("4286", RED, 1).add("4286", WHITE, 1).build();

            assertThat(first.covers(README_SET)).isFalse();
            assertThat(second.covers(README_SET)).isFalse();
            assertThat(first.plus(second).covers(README_SET)).isTrue();
        }
    }

    @Nested
    class Min {

        @Test
        void keepsOnlySharedPiecesAtTheLowerCount() {
            Inventory a = Inventory.builder().add("3023", BLUE, 2).add("4286", RED, 7).build();
            Inventory b = Inventory.builder().add("3023", BLUE, 5).add("4286", WHITE, 1).build();

            assertThat(a.min(b)).isEqualTo(Inventory.builder().add("3023", BLUE, 2).build());
        }

        @Test
        void isSymmetric() {
            Inventory a = Inventory.builder().add("3023", BLUE, 2).add("4286", RED, 7).build();
            Inventory b = Inventory.builder().add("3023", BLUE, 5).add("4286", RED, 3).build();

            assertThat(a.min(b)).isEqualTo(b.min(a));
        }

        @Test
        void resultIsCoveredByBothOperands() {
            Inventory a = Inventory.builder().add("3023", BLUE, 2).add("4286", RED, 7).build();
            Inventory b = Inventory.builder().add("3023", BLUE, 5).add("4286", RED, 3).build();

            Inventory common = a.min(b);

            assertThat(a.covers(common)).isTrue();
            assertThat(b.covers(common)).isTrue();
        }

        @Test
        void withEmptyIsEmpty() {
            assertThat(README_SET.min(Inventory.empty()).isEmpty()).isTrue();
        }
    }

    @Nested
    class ValueSemantics {

        @Test
        void equalContentsAreEqualWithEqualHashCodes() {
            Inventory a = Inventory.builder().add("3023", BLUE, 2).add("4286", RED, 1).build();
            Inventory b = Inventory.builder().add("4286", RED, 1).add("3023", BLUE, 2).build();

            assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
        }

        @Test
        void differentCountsAreNotEqual() {
            Inventory a = Inventory.builder().add("3023", BLUE, 2).build();
            Inventory b = Inventory.builder().add("3023", BLUE, 3).build();

            assertThat(a).isNotEqualTo(b);
            assertThat(a).isNotEqualTo("not an inventory");
        }

        @Test
        void toStringListsPieces() {
            assertThat(README_SET.toString()).startsWith("Inventory{").contains("3023");
        }
    }
}
