package org.work.buildercatalogue.application.port.in;

import org.work.buildercatalogue.domain.model.CustomBuildResult;

/**
 * Inbound port, stretch goal 2: what is the largest piece collection a custom build can use so
 * that enough other users could build it?
 */
public interface PlanCustomBuildUseCase {

    /**
     * Plans the largest custom build the user can design that a given share of other users could build.
     *
     * @param username  the designer's catalogue username, e.g. "megabuilder99"
     * @param threshold the share of other users who must be able to build it, in (0, 1]
     * @return the piece collection and the users able to build it
     * @throws org.work.buildercatalogue.domain.exception.UserNotFoundException if no such user
     *         exists (checked first)
     * @throws IllegalArgumentException if {@code threshold} is outside (0, 1]
     */
    CustomBuildResult planCustomBuild(String username, double threshold);
}
