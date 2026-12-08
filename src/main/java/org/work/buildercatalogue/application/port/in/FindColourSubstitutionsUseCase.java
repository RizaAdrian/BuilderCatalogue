package org.work.buildercatalogue.application.port.in;

import org.work.buildercatalogue.domain.model.ColourSubstitution;

import java.util.List;

/** Inbound port, stretch goal 3: which new sets can this user build by substituting colours? */
public interface FindColourSubstitutionsUseCase {

    /**
     * Finds every set the user cannot build as it is but could build after swapping colours.
     *
     * @param username the user's catalogue username, e.g. "dr_crocodile"
     * @return the sets buildable only with a colour substitution, each with one valid scheme,
     *         sorted by set name; empty if none
     * @throws org.work.buildercatalogue.domain.exception.UserNotFoundException if no such user exists
     */
    List<ColourSubstitution> findColourSubstitutions(String username);
}
