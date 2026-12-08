package org.work.buildercatalogue.application.port.in;

import org.work.buildercatalogue.domain.model.CollaborationResult;

/** Inbound port, stretch goal 1: which other users could this user pool pieces with to build the set? */
public interface FindCollaboratorsUseCase {

    /**
     * Finds the smallest groups of other users whose pieces make up what the user lacks for the set.
     *
     * @param username the user's catalogue username, e.g. "landscape-artist"
     * @param setName  the set's catalogue name, e.g. "tropical-island"
     * @return the user's missing pieces and the minimal collaborator groups
     * @throws org.work.buildercatalogue.domain.exception.UserNotFoundException if no such user
     *         exists (checked first)
     * @throws org.work.buildercatalogue.domain.exception.SetNotFoundException  if no such set exists
     */
    CollaborationResult findCollaborators(String username, String setName);
}
