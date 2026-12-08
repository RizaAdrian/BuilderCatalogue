package org.work.buildercatalogue.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CombinationsTest {

    @Test
    void enumeratesAllCombinationsInLexicographicOrder() {
        assertThat(collect(4, 2)).containsExactly(
                List.of(0, 1), List.of(0, 2), List.of(0, 3),
                List.of(1, 2), List.of(1, 3),
                List.of(2, 3));
    }

    @Test
    void chooseZeroYieldsOneEmptyCombination() {
        assertThat(collect(3, 0)).containsExactly(List.of());
    }

    @Test
    void chooseAllYieldsOneFullCombination() {
        assertThat(collect(3, 3)).containsExactly(List.of(0, 1, 2));
    }

    @Test
    void impossibleSizesYieldNothing() {
        assertThat(collect(3, 4)).isEmpty();
        assertThat(collect(3, -1)).isEmpty();
    }

    @ParameterizedTest(name = "C({0},{1}) = {2}")
    @CsvSource({
            "10, 5, 252",   // the custom-build search size with today's 10 other users
            "10, 1, 10",
            "10, 0, 1",
            "10, 10, 1",
            "5, 2, 10",
            "5, 3, 10",     // symmetric with C(5,2)
            "3, 4, 0",
            "3, -1, 0"
    })
    void countMatchesBinomialCoefficient(int n, int k, long expected) {
        assertThat(Combinations.count(n, k)).isEqualTo(expected);
    }

    @Test
    void countAgreesWithEnumeration() {
        for (int n = 0; n <= 8; n++) {
            for (int k = 0; k <= n; k++) {
                assertThat(Combinations.count(n, k)).as("C(%d,%d)", n, k).isEqualTo(collect(n, k).size());
            }
        }
    }

    @Test
    void countSaturatesInsteadOfOverflowing() {
        assertThat(Combinations.count(1000, 500)).isEqualTo(Long.MAX_VALUE);
    }

    private static List<List<Integer>> collect(int n, int k) {
        List<List<Integer>> all = new ArrayList<>();
        Combinations.forEach(n, k, indices -> {
            List<Integer> copy = new ArrayList<>();
            for (int index : indices) {
                copy.add(index);
            }
            all.add(copy);
        });
        return all;
    }
}
