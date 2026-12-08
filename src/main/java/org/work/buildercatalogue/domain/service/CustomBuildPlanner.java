package org.work.buildercatalogue.domain.service;

import org.work.buildercatalogue.domain.model.CustomBuildResult;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.User;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Finds the largest collection of pieces a designer can use for a custom build such that at least
 * a given fraction of the other users could complete it from their own inventories.
 *
 * <p>For a fixed group of users, the best collection is the element-wise minimum of the designer's
 * inventory and every member's inventory. Adding a member can only shrink that minimum, so the
 * optimum is always reached by a group of exactly {@code k = ceil(threshold * n)} users. The
 * planner therefore searches every group of size k exactly (C(10,5) = 252 with the current
 * catalogue). If that would exceed {@code maxExactCombinations}, it falls back to a greedy
 * heuristic that repeatedly drops the user who constrains the collection most; the greedy result
 * is valid but not guaranteed optimal.
 */
public class CustomBuildPlanner {

    /** Above this many candidate groups the exact search is skipped in favour of the greedy heuristic. */
    static final long DEFAULT_MAX_EXACT_COMBINATIONS = 2_000_000;

    private final long maxExactCombinations;

    /** Creates a planner using the exact search up to {@value #DEFAULT_MAX_EXACT_COMBINATIONS} groups. */
    public CustomBuildPlanner() {
        this(DEFAULT_MAX_EXACT_COMBINATIONS);
    }

    /**
     * Creates a planner with a custom limit on the exact search.
     *
     * @param maxExactCombinations the most candidate groups to search exactly; above it the
     *                             greedy heuristic is used. 0 always uses greedy.
     */
    public CustomBuildPlanner(long maxExactCombinations) {
        this.maxExactCombinations = maxExactCombinations;
    }

    /**
     * Finds the largest piece collection (by total count) that the designer owns, and that at
     * least {@code ceil(threshold x n)} of the n other users each own in full.
     *
     * @param designer  the user designing the custom build
     * @param allUsers  every user in the catalogue; may include {@code designer}, who is skipped
     * @param threshold the share of other users who must be able to build it, in (0, 1].
     *                  A tiny floating-point tolerance applies: 0.07 x 100 = 7.000000000000001 still
     *                  means 7 users. A threshold so small that threshold x n is below about 1e-9
     *                  therefore requires 0 users.
     * @return the piece collection, every other user who could build it (sorted, possibly more
     *         than required), and how many other users were considered. With no other users,
     *         the designer's whole inventory.
     * @throws IllegalArgumentException if {@code threshold} is not in (0, 1], or is NaN
     */
    public CustomBuildResult plan(User designer, List<User> allUsers, double threshold) {
        if (!(threshold > 0.0 && threshold <= 1.0)) {
            throw new IllegalArgumentException("threshold must be in (0, 1], was " + threshold);
        }
        List<User> others = allUsers.stream()
                .filter(user -> !user.id().equals(designer.id()))
                .sorted(Comparator.comparing(User::username))
                .toList();
        if (others.isEmpty()) {
            return new CustomBuildResult(designer.inventory(), List.of(), 0);
        }

        int required = (int) Math.ceil(threshold * others.size() - 1e-9);
        Inventory best = Combinations.count(others.size(), required) <= maxExactCombinations
                ? exactSearch(designer, others, required)
                : greedySearch(designer, others, required);

        List<String> ableToBuild = others.stream()
                .filter(user -> user.inventory().covers(best))
                .map(User::username)
                .toList();
        return new CustomBuildResult(best, ableToBuild, others.size());
    }

    private static Inventory exactSearch(User designer, List<User> others, int groupSize) {
        Inventory[] best = {Inventory.empty()};
        int[] bestTotal = {-1};
        Combinations.forEach(others.size(), groupSize, indices -> {
            Inventory common = designer.inventory();
            for (int index : indices) {
                common = common.min(others.get(index).inventory());
            }
            int total = common.totalCount();
            if (total > bestTotal[0]) {
                bestTotal[0] = total;
                best[0] = common;
            }
        });
        return best[0];
    }

    private static Inventory greedySearch(User designer, List<User> others, int groupSize) {
        List<User> group = new ArrayList<>(others);
        while (group.size() > groupSize) {
            int dropIndex = 0;
            int bestTotal = -1;
            for (int i = 0; i < group.size(); i++) {
                int total = commonPieces(designer, group, i).totalCount();
                if (total > bestTotal) {
                    bestTotal = total;
                    dropIndex = i;
                }
            }
            group.remove(dropIndex);
        }
        return commonPieces(designer, group, -1);
    }

    private static Inventory commonPieces(User designer, List<User> group, int skipIndex) {
        Inventory common = designer.inventory();
        for (int i = 0; i < group.size(); i++) {
            if (i != skipIndex) {
                common = common.min(group.get(i).inventory());
            }
        }
        return common;
    }
}
