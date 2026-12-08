package org.work.buildercatalogue.application.port.out;

import org.work.buildercatalogue.domain.model.BrickSet;

import java.util.List;
import java.util.Optional;

/** Outbound port: where sets and their piece requirements come from. */
public interface LoadSetPort {

    /**
     * Looks up one set with its full piece requirements.
     *
     * @param name the set's catalogue name
     * @return the set, or empty if no such set exists
     */
    Optional<BrickSet> findByName(String name);

    /**
     * Loads every set with its full piece requirements. This may be expensive, so callers should
     * validate their input first.
     *
     * @return all sets in the catalogue
     */
    List<BrickSet> findAllSets();
}
