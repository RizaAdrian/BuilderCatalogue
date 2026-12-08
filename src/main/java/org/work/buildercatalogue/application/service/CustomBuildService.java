package org.work.buildercatalogue.application.service;

import org.work.buildercatalogue.application.port.in.PlanCustomBuildUseCase;
import org.work.buildercatalogue.application.port.out.LoadUserPort;
import org.work.buildercatalogue.domain.exception.UserNotFoundException;
import org.work.buildercatalogue.domain.model.CustomBuildResult;
import org.work.buildercatalogue.domain.model.User;
import org.work.buildercatalogue.domain.service.CustomBuildPlanner;

/**
 * Checks the designer exists, loads every user, then delegates to {@link CustomBuildPlanner}.
 * The threshold is validated by the planner, after the users are loaded (see audit 06).
 */
public class CustomBuildService implements PlanCustomBuildUseCase {

    private final LoadUserPort loadUserPort;
    private final CustomBuildPlanner planner;

    /**
     * Creates the service.
     *
     * @param loadUserPort where users come from
     * @param planner      the domain logic
     */
    public CustomBuildService(LoadUserPort loadUserPort, CustomBuildPlanner planner) {
        this.loadUserPort = loadUserPort;
        this.planner = planner;
    }

    @Override
    public CustomBuildResult planCustomBuild(String username, double threshold) {
        User designer = loadUserPort.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException(username));
        return planner.plan(designer, loadUserPort.findAllUsers(), threshold);
    }
}
