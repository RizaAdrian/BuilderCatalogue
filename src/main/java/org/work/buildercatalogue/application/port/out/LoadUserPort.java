package org.work.buildercatalogue.application.port.out;

import org.work.buildercatalogue.domain.model.User;

import java.util.List;
import java.util.Optional;

/** Outbound port: where users and their inventories come from. */
public interface LoadUserPort {

    /**
     * Looks up one user with their full inventory.
     *
     * @param username the user's catalogue username
     * @return the user, or empty if no such user exists
     */
    Optional<User> findByUsername(String username);

    /**
     * Loads every user with their full inventory. This may be expensive, so callers should
     * validate their input first.
     *
     * @return all users in the catalogue
     */
    List<User> findAllUsers();
}
