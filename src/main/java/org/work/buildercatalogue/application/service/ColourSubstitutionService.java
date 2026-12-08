package org.work.buildercatalogue.application.service;

import org.work.buildercatalogue.application.port.in.FindColourSubstitutionsUseCase;
import org.work.buildercatalogue.application.port.out.LoadSetPort;
import org.work.buildercatalogue.application.port.out.LoadUserPort;
import org.work.buildercatalogue.domain.exception.UserNotFoundException;
import org.work.buildercatalogue.domain.model.ColourSubstitution;
import org.work.buildercatalogue.domain.model.User;
import org.work.buildercatalogue.domain.service.ColourSubstitutionFinder;

import java.util.List;

/** Loads the user and the sets through the outbound ports, then delegates to {@link ColourSubstitutionFinder}. */
public class ColourSubstitutionService implements FindColourSubstitutionsUseCase {

    private final LoadUserPort loadUserPort;
    private final LoadSetPort loadSetPort;
    private final ColourSubstitutionFinder finder;

    /**
     * Creates the service.
     *
     * @param loadUserPort where users come from
     * @param loadSetPort  where sets come from
     * @param finder       the domain logic
     */
    public ColourSubstitutionService(LoadUserPort loadUserPort, LoadSetPort loadSetPort, ColourSubstitutionFinder finder) {
        this.loadUserPort = loadUserPort;
        this.loadSetPort = loadSetPort;
        this.finder = finder;
    }

    @Override
    public List<ColourSubstitution> findColourSubstitutions(String username) {
        User user = loadUserPort.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException(username));
        return finder.findSubstitutableSets(user, loadSetPort.findAllSets());
    }
}
