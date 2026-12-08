package org.work.buildercatalogue.domain.service;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Decides whether every left vertex of a bipartite graph can be given its own right vertex.
 *
 * <p>It uses Kuhn's augmenting-path algorithm for maximum bipartite matching. Left vertices are
 * handled in index order and each one tries its candidates in list order, so the result is
 * deterministic and the first candidate wins whenever there is no conflict. When a candidate is
 * already taken, the current owner is asked to move to another candidate (the augmenting path).
 * The time complexity is O(V·E), where V is the number of left vertices and E the number of
 * candidate edges.
 *
 * <p>It is used to decide whether every colour of a set can receive its own replacement colour:
 * the left vertices are the set colours, the right vertices are the available colours, and a
 * greedy choice could strand a colour that a smarter assignment would have served.
 */
final class BipartiteMatcher {

    private static final int UNMATCHED = -1;

    private BipartiteMatcher() {
    }

    /**
     * Finds a matching that covers every left vertex, if one exists.
     *
     * @param candidates for each left vertex, the right vertices it may use, in order of preference
     * @param rightCount the number of right vertices, numbered {@code 0} to {@code rightCount - 1}
     * @return the right vertex of every left vertex (index {@code i} holds the match of left
     *         vertex {@code i}), or empty if no matching covers every left vertex; an empty left
     *         side gives an empty array
     * @throws IllegalArgumentException if {@code rightCount} is negative or any candidate is
     *                                  outside {@code 0..rightCount - 1}
     */
    static Optional<int[]> matchAll(List<List<Integer>> candidates, int rightCount) {
        validate(candidates, rightCount);
        int leftCount = candidates.size();
        if (leftCount > rightCount) {
            return Optional.empty();
        }
        int[] leftOfRight = new int[rightCount];
        Arrays.fill(leftOfRight, UNMATCHED);
        for (int left = 0; left < leftCount; left++) {
            if (!tryAssign(left, candidates, leftOfRight, new boolean[rightCount])) {
                return Optional.empty();
            }
        }
        int[] rightOfLeft = new int[leftCount];
        for (int right = 0; right < rightCount; right++) {
            if (leftOfRight[right] != UNMATCHED) {
                rightOfLeft[leftOfRight[right]] = right;
            }
        }
        return Optional.of(rightOfLeft);
    }

    /**
     * Checks the arguments before any matching starts, so bad input is reported even when the
     * answer would be empty anyway.
     *
     * @param candidates the candidate lists to check
     * @param rightCount the number of right vertices
     * @throws IllegalArgumentException if {@code rightCount} is negative or a candidate is out of range
     */
    private static void validate(List<List<Integer>> candidates, int rightCount) {
        if (rightCount < 0) {
            throw new IllegalArgumentException("rightCount must not be negative: " + rightCount);
        }
        for (int left = 0; left < candidates.size(); left++) {
            for (int right : candidates.get(left)) {
                if (right < 0 || right >= rightCount) {
                    throw new IllegalArgumentException(
                            "Candidate " + right + " of left vertex " + left
                                    + " is outside 0.." + (rightCount - 1));
                }
            }
        }
    }

    /**
     * Tries to give {@code left} a right vertex, moving earlier vertices along an augmenting path
     * when needed.
     *
     * @param left        the left vertex to place
     * @param candidates  the candidate lists of all left vertices
     * @param leftOfRight the current owner of each right vertex, or {@code -1}; updated on success
     * @param visited     right vertices already tried in this search
     * @return {@code true} if {@code left} was placed
     */
    private static boolean tryAssign(int left, List<List<Integer>> candidates,
                                     int[] leftOfRight, boolean[] visited) {
        for (int right : candidates.get(left)) {
            if (visited[right]) {
                continue;
            }
            visited[right] = true;
            if (leftOfRight[right] == UNMATCHED || tryAssign(leftOfRight[right], candidates, leftOfRight, visited)) {
                leftOfRight[right] = left;
                return true;
            }
        }
        return false;
    }
}
