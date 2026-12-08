package org.work.buildercatalogue.domain.model;

import java.util.List;

/**
 * What a user lacks for a set, and who could lend it to them.
 *
 * @param missingPieces      what the user lacks to build the set on their own
 * @param collaboratorGroups the smallest groups of other users whose pooled inventories cover
 *                           {@code missingPieces}; empty when the user needs no help or no group can help
 */
public record CollaborationResult(Inventory missingPieces, List<List<String>> collaboratorGroups) {

    /**
     * Copies the groups so that the result is immutable.
     *
     * @throws NullPointerException if {@code collaboratorGroups} or any group in it is null
     */
    public CollaborationResult {
        collaboratorGroups = collaboratorGroups.stream().map(List::copyOf).toList();
    }

    /**
     * Tells whether the user already owns everything the set needs.
     *
     * @return {@code true} if nothing is missing
     */
    public boolean canBuildAlone() {
        return missingPieces.isEmpty();
    }
}
