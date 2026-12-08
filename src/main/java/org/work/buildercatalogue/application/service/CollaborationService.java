package org.work.buildercatalogue.application.service;

import org.work.buildercatalogue.application.port.in.FindCollaboratorsUseCase;
import org.work.buildercatalogue.application.port.out.LoadSetPort;
import org.work.buildercatalogue.application.port.out.LoadUserPort;
import org.work.buildercatalogue.domain.exception.SetNotFoundException;
import org.work.buildercatalogue.domain.exception.UserNotFoundException;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.CollaborationResult;
import org.work.buildercatalogue.domain.model.User;
import org.work.buildercatalogue.domain.service.CollaborationFinder;

/**
 * Checks the user, then the set, and only then loads every user, so a bad request fails without
 * the expensive load. Delegates to {@link CollaborationFinder}.
 */
public class CollaborationService implements FindCollaboratorsUseCase {

    private final LoadUserPort loadUserPort;
    private final LoadSetPort loadSetPort;
    private final CollaborationFinder finder;

    /**
     * Creates the service.
     *
     * @param loadUserPort where users come from
     * @param loadSetPort  where sets come from
     * @param finder       the domain logic
     */
    public CollaborationService(LoadUserPort loadUserPort, LoadSetPort loadSetPort, CollaborationFinder finder) {
        this.loadUserPort = loadUserPort;
        this.loadSetPort = loadSetPort;
        this.finder = finder;
    }

    @Override
    public CollaborationResult findCollaborators(String username, String setName) {
        User user = loadUserPort.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException(username));
        BrickSet set = loadSetPort.findByName(setName)
                .orElseThrow(() -> new SetNotFoundException(setName));
        return finder.find(user, set, loadUserPort.findAllUsers());
    }
}
