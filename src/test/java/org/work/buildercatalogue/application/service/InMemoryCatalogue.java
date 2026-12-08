package org.work.buildercatalogue.application.service;

import org.work.buildercatalogue.application.port.out.LoadSetPort;
import org.work.buildercatalogue.application.port.out.LoadUserPort;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.User;

import java.util.List;
import java.util.Optional;

/**
 * Test double for both outbound ports. It records how often the expensive "load everything"
 * calls are made, so tests can check that services fail fast without loading the whole catalogue.
 */
final class InMemoryCatalogue implements LoadUserPort, LoadSetPort {

    private final List<User> users;
    private final List<BrickSet> sets;
    int findAllUsersCalls;
    int findAllSetsCalls;
    int findSetByNameCalls;

    InMemoryCatalogue(List<User> users, List<BrickSet> sets) {
        this.users = List.copyOf(users);
        this.sets = List.copyOf(sets);
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return users.stream().filter(u -> u.username().equals(username)).findFirst();
    }

    @Override
    public List<User> findAllUsers() {
        findAllUsersCalls++;
        return users;
    }

    @Override
    public Optional<BrickSet> findByName(String name) {
        findSetByNameCalls++;
        return sets.stream().filter(s -> s.name().equals(name)).findFirst();
    }

    @Override
    public List<BrickSet> findAllSets() {
        findAllSetsCalls++;
        return sets;
    }
}
