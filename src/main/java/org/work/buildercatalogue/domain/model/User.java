package org.work.buildercatalogue.domain.model;

import java.util.Objects;

/**
 * A catalogue user and the pieces they own.
 *
 * @param id        the catalogue's user id
 * @param username  the user's unique name, e.g. "brickfan35"
 * @param inventory every piece the user owns
 */
public record User(String id, String username, Inventory inventory) {

    /**
     * Validates that every field is present.
     *
     * @throws NullPointerException if any field is null
     */
    public User {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(inventory, "inventory");
    }
}
