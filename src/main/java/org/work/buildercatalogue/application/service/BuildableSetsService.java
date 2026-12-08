package org.work.buildercatalogue.application.service;

import org.work.buildercatalogue.application.port.in.FindBuildableSetsUseCase;
import org.work.buildercatalogue.application.port.out.LoadSetPort;
import org.work.buildercatalogue.application.port.out.LoadUserPort;
import org.work.buildercatalogue.domain.exception.UserNotFoundException;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.User;
import org.work.buildercatalogue.domain.service.BuildabilityCalculator;

import java.util.List;

/** Loads the user and the sets through the outbound ports, then delegates to {@link BuildabilityCalculator}. */
public class BuildableSetsService implements FindBuildableSetsUseCase {

    private final LoadUserPort loadUserPort;
    private final LoadSetPort loadSetPort;
    private final BuildabilityCalculator calculator;

    /**
     * Creates the service.
     *
     * @param loadUserPort where users come from
     * @param loadSetPort  where sets come from
     * @param calculator   the domain logic
     */
    public BuildableSetsService(LoadUserPort loadUserPort, LoadSetPort loadSetPort, BuildabilityCalculator calculator) {
        this.loadUserPort = loadUserPort;
        this.loadSetPort = loadSetPort;
        this.calculator = calculator;
    }

    @Override
    public List<BrickSet> findBuildableSets(String username) {
        User user = loadUserPort.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException(username));
        return calculator.buildableSets(user, loadSetPort.findAllSets());
    }
}
