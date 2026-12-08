package org.work.buildercatalogue.application.port.in;

import org.work.buildercatalogue.domain.model.BrickSet;

import java.util.List;

/** Inbound port, the core README question: which sets can this user build from their own inventory? */
public interface FindBuildableSetsUseCase {

    /**
     * Finds every set the user could build on their own, judging each set independently.
     *
     * @param username the user's catalogue username, e.g. "brickfan35"
     * @return the buildable sets, sorted by name; empty if none
     * @throws org.work.buildercatalogue.domain.exception.UserNotFoundException if no such user exists
     */
    List<BrickSet> findBuildableSets(String username);
}
