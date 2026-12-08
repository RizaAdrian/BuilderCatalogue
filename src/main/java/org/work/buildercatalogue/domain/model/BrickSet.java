package org.work.buildercatalogue.domain.model;

import java.util.Objects;

/**
 * A buildable set and the exact pieces (design, colour, quantity) it requires.
 *
 * @param id           the catalogue's set id
 * @param name         the set's unique name, e.g. "tropical-island"
 * @param setNumber    the catalogue set number, e.g. "277XX"; may be null
 * @param requirements every piece needed to build the set
 */
public record BrickSet(String id, String name, String setNumber, Inventory requirements) {

    /**
     * Validates that id, name and requirements are present.
     *
     * @throws NullPointerException if {@code id}, {@code name} or {@code requirements} is null
     */
    public BrickSet {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(requirements, "requirements");
    }
}
