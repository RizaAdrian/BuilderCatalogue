package org.work.buildercatalogue.domain.model;

import java.util.List;

/**
 * The pieces a custom build should be restricted to, and who could build it.
 *
 * @param pieces           the largest piece collection that the designer and every user in
 *                         {@code usersAbleToBuild} own
 * @param usersAbleToBuild the other users who could complete a build restricted to {@code pieces}
 * @param otherUserCount   how many other users were considered, for context
 */
public record CustomBuildResult(Inventory pieces, List<String> usersAbleToBuild, int otherUserCount) {

    /**
     * Copies the user list so that the result is immutable.
     *
     * @throws NullPointerException if {@code usersAbleToBuild} or any name in it is null
     */
    public CustomBuildResult {
        usersAbleToBuild = List.copyOf(usersAbleToBuild);
    }
}
