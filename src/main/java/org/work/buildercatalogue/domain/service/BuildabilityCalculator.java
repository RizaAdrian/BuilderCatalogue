package org.work.buildercatalogue.domain.service;

import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.User;

import java.util.Comparator;
import java.util.List;

/** Decides which sets a user can build entirely from their own inventory. */
public class BuildabilityCalculator {

    /** Creates a calculator. It holds no state, so one instance can be shared. */
    public BuildabilityCalculator() {
    }

    /**
     * Tells whether the user owns every piece the set needs, in the right colour and quantity.
     *
     * @param user the user whose inventory is checked
     * @param set  the set to build
     * @return {@code true} if the user's inventory covers the set's requirements
     */
    public boolean canBuild(User user, BrickSet set) {
        return user.inventory().covers(set.requirements());
    }

    /**
     * Returns the sets the user could build. Each set is judged on its own: two sets that both
     * need all of the user's pieces are both returned, though they can't be built at the same time.
     *
     * @param user the user whose inventory is checked
     * @param sets the candidate sets
     * @return the buildable sets, sorted by name
     */
    public List<BrickSet> buildableSets(User user, List<BrickSet> sets) {
        return sets.stream()
                .filter(set -> canBuild(user, set))
                .sorted(Comparator.comparing(BrickSet::name))
                .toList();
    }
}
