package org.work.buildercatalogue.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BipartiteMatcherTest {

    @Test
    void matchesEachLeftVertexToItsDistinctObviousCandidate() {
        List<List<Integer>> candidates = List.of(List.of(0), List.of(1), List.of(2));

        Optional<int[]> result = BipartiteMatcher.matchAll(candidates, 3);

        assertThat(result).isPresent();
        assertThat(result.get()).containsExactly(0, 1, 2);
    }

    @Test
    void reassignsAnEarlierVertexWhenAnAugmentingPathIsNeeded() {
        // Greedy first-choice would give left 0 -> 0 and strand left 1.
        List<List<Integer>> candidates = List.of(List.of(0, 1), List.of(0));

        Optional<int[]> result = BipartiteMatcher.matchAll(candidates, 2);

        assertThat(result).isPresent();
        assertThat(result.get()).containsExactly(1, 0);
    }

    @Test
    void reassignsAChainOfThreeVerticesToFitTheLastOne() {
        // Left 0..2 first take 0,1,2; left 3 only fits 0, which forces 0->1, 1->2, 2->3.
        List<List<Integer>> candidates = List.of(
                List.of(0, 1), List.of(1, 2), List.of(2, 3), List.of(0));

        Optional<int[]> result = BipartiteMatcher.matchAll(candidates, 4);

        assertThat(result).isPresent();
        assertThat(result.get()).containsExactly(1, 2, 3, 0);
    }

    @Test
    void reportsNoMatchingWhenTwoLeftVerticesCompeteForTheSameSingleRightVertex() {
        List<List<Integer>> candidates = List.of(List.of(0), List.of(0));

        assertThat(BipartiteMatcher.matchAll(candidates, 2)).isEmpty();
    }

    @Test
    void reportsNoMatchingWhenAChainCannotBeResolved() {
        // Three left vertices share only two right vertices (Hall's condition violated).
        List<List<Integer>> candidates = List.of(List.of(0, 1), List.of(0, 1), List.of(0, 1));

        assertThat(BipartiteMatcher.matchAll(candidates, 3)).isEmpty();
    }

    @Test
    void reportsNoMatchingWhenALeftVertexHasNoCandidates() {
        List<List<Integer>> candidates = List.of(List.of(0), List.of());

        assertThat(BipartiteMatcher.matchAll(candidates, 2)).isEmpty();
    }

    @Test
    void reportsNoMatchingWhenThereAreMoreLeftThanRightVertices() {
        List<List<Integer>> candidates = List.of(List.of(0), List.of(0), List.of(0));

        assertThat(BipartiteMatcher.matchAll(candidates, 1)).isEmpty();
    }

    @Test
    void anEmptyLeftSideMatchesTriviallyWithAnEmptyArray() {
        Optional<int[]> result = BipartiteMatcher.matchAll(List.of(), 5);

        assertThat(result).isPresent();
        assertThat(result.get()).isEmpty();
    }

    @Test
    void anEmptyLeftSideMatchesEvenWithNoRightVertices() {
        Optional<int[]> result = BipartiteMatcher.matchAll(List.of(), 0);

        assertThat(result).isPresent();
        assertThat(result.get()).isEmpty();
    }

    @Test
    void choosesTheFirstCandidateInPreferenceOrderWhenThereIsNoConflict() {
        List<List<Integer>> candidates = List.of(List.of(2, 0, 1), List.of(1, 0));

        Optional<int[]> result = BipartiteMatcher.matchAll(candidates, 3);

        assertThat(result).isPresent();
        assertThat(result.get()).containsExactly(2, 1);
    }

    @Test
    void fallsBackToTheNextCandidateWhenThePreferredOneIsTakenAndCannotBeFreed() {
        // Left 1 prefers 0 but left 0 holds it with no alternative, so left 1 takes 1.
        List<List<Integer>> candidates = List.of(List.of(0), List.of(0, 1));

        Optional<int[]> result = BipartiteMatcher.matchAll(candidates, 2);

        assertThat(result).isPresent();
        assertThat(result.get()).containsExactly(0, 1);
    }

    @Test
    void givesTheSameResultForTheSameInputEveryTime() {
        List<List<Integer>> candidates = List.of(
                List.of(0, 1, 2), List.of(0, 1), List.of(1, 2), List.of(0, 2, 3));

        int[] first = BipartiteMatcher.matchAll(candidates, 4).orElseThrow();
        int[] second = BipartiteMatcher.matchAll(candidates, 4).orElseThrow();

        assertThat(second).containsExactly(first);
    }

    @Test
    void rejectsACandidateAboveTheRightRange() {
        List<List<Integer>> candidates = List.of(List.of(0, 2));

        assertThatThrownBy(() -> BipartiteMatcher.matchAll(candidates, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsANegativeCandidate() {
        List<List<Integer>> candidates = List.of(List.of(-1));

        assertThatThrownBy(() -> BipartiteMatcher.matchAll(candidates, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsACandidateOutOfRangeEvenWhenNoMatchingExists() {
        // Left 0 has no candidates so the answer would be empty, but the bad id in left 1 must still be reported.
        List<List<Integer>> candidates = List.of(List.of(), List.of(5));

        assertThatThrownBy(() -> BipartiteMatcher.matchAll(candidates, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsAnOutOfRangeCandidateEvenWhenThereAreMoreLeftThanRightVertices() {
        // Three left vertices and one right vertex would exit early with an empty result,
        // but validation must run first and report the bad id 9.
        List<List<Integer>> candidates = List.of(List.of(9), List.of(0), List.of(0));

        assertThatThrownBy(() -> BipartiteMatcher.matchAll(candidates, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsANegativeRightCount() {
        assertThatThrownBy(() -> BipartiteMatcher.matchAll(List.of(), -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("solvableInputs")
    void producesAValidMatchingCoveringEveryLeftVertex(String name, List<List<Integer>> candidates, int rightCount) {
        Optional<int[]> result = BipartiteMatcher.matchAll(candidates, rightCount);

        assertThat(result).isPresent();
        assertIsValidMatching(result.get(), candidates);
    }

    static Stream<Object[]> solvableInputs() {
        return Stream.of(
                new Object[]{"identity", List.of(List.of(0), List.of(1), List.of(2)), 3},
                new Object[]{"single augmenting path", List.of(List.of(0, 1), List.of(0)), 2},
                new Object[]{"three-step chain",
                        List.of(List.of(0, 1), List.of(1, 2), List.of(2, 3), List.of(0)), 4},
                new Object[]{"spare right vertices", List.of(List.of(4, 3), List.of(3), List.of(0, 4)), 5},
                new Object[]{"full permutation needed",
                        List.of(List.of(0, 1, 2), List.of(0, 1), List.of(0)), 3},
                new Object[]{"empty left side", List.of(), 3}
        );
    }

    private static void assertIsValidMatching(int[] matching, List<List<Integer>> candidates) {
        assertThat(matching).hasSize(candidates.size());
        Set<Integer> used = new HashSet<>();
        for (int left = 0; left < matching.length; left++) {
            assertThat(candidates.get(left)).as("left %d is matched to one of its candidates", left)
                    .contains(matching[left]);
            assertThat(used.add(matching[left])).as("right vertex %d is used once", matching[left]).isTrue();
        }
    }
}
