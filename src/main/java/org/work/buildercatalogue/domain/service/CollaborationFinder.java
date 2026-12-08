package org.work.buildercatalogue.domain.service;

import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.CollaborationResult;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.User;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Finds the smallest groups of other users whose pooled inventories make up what a user is
 * missing for a set.
 *
 * <p>The search tries group size 1, then 2, and so on, and stops at the first size that yields
 * any group, so every reported group is minimal. Only users who own at least one missing piece are
 * candidates. The search is exponential in the number of candidates, so {@code maxGroupSize}
 * bounds it; with the current catalogue (10 other users) a full search is trivial.
 */
public class CollaborationFinder {

    private final int maxGroupSize;

    /** Creates a finder that searches groups of any size. */
    public CollaborationFinder() {
        this(Integer.MAX_VALUE);
    }

    /**
     * Creates a finder that gives up beyond a group size, to bound the exponential search.
     *
     * @param maxGroupSize the largest group to try
     * @throws IllegalArgumentException if {@code maxGroupSize} is less than 1
     */
    public CollaborationFinder(int maxGroupSize) {
        if (maxGroupSize < 1) {
            throw new IllegalArgumentException("maxGroupSize must be at least 1");
        }
        this.maxGroupSize = maxGroupSize;
    }

    /**
     * Finds the smallest groups of other users who could lend the user the pieces they lack for a set.
     * The user is never counted as their own collaborator.
     *
     * @param user     the user who wants to build the set
     * @param set      the set to build
     * @param allUsers every user in the catalogue; may include {@code user}, who is skipped
     * @return what the user is missing, plus every minimal group of usernames (each sorted, in
     *         lexicographic order) whose pooled inventories cover it. The groups are empty when
     *         the user needs no help, or when no group within {@code maxGroupSize} is enough.
     */
    public CollaborationResult find(User user, BrickSet set, List<User> allUsers) {
        Inventory deficit = user.inventory().missing(set.requirements());
        if (deficit.isEmpty()) {
            return new CollaborationResult(deficit, List.of());
        }

        List<User> candidates = allUsers.stream()
                .filter(other -> !other.id().equals(user.id()))
                .filter(other -> !other.inventory().min(deficit).isEmpty())
                .sorted(Comparator.comparing(User::username))
                .toList();

        int largestSize = Math.min(maxGroupSize, candidates.size());
        for (int size = 1; size <= largestSize; size++) {
            List<List<String>> groups = groupsOfSizeCovering(candidates, size, deficit);
            if (!groups.isEmpty()) {
                return new CollaborationResult(deficit, groups);
            }
        }
        return new CollaborationResult(deficit, List.of());
    }

    private static List<List<String>> groupsOfSizeCovering(List<User> candidates, int size, Inventory deficit) {
        List<List<String>> groups = new ArrayList<>();
        Combinations.forEach(candidates.size(), size, indices -> {
            Inventory pooled = Inventory.empty();
            for (int index : indices) {
                pooled = pooled.plus(candidates.get(index).inventory());
            }
            if (pooled.covers(deficit)) {
                List<String> group = new ArrayList<>(size);
                for (int index : indices) {
                    group.add(candidates.get(index).username());
                }
                groups.add(group);
            }
        });
        return groups;
    }
}
