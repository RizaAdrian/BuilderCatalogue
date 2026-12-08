package org.work.buildercatalogue.adapter.in.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.work.buildercatalogue.adapter.in.web.CatalogueResponses.BuildableSetsResponse;
import org.work.buildercatalogue.adapter.in.web.CatalogueResponses.CollaboratorsResponse;
import org.work.buildercatalogue.adapter.in.web.CatalogueResponses.CustomBuildResponse;
import org.work.buildercatalogue.adapter.in.web.CatalogueResponses.SetResponse;
import org.work.buildercatalogue.application.port.in.FindBuildableSetsUseCase;
import org.work.buildercatalogue.application.port.in.FindCollaboratorsUseCase;
import org.work.buildercatalogue.application.port.in.PlanCustomBuildUseCase;

import java.util.List;

/**
 * Inbound REST adapter: one endpoint per README question. It depends only on the inbound use-case
 * ports. Errors are mapped by {@link GlobalExceptionHandler}: 404 for an unknown user or set,
 * 400 for invalid input.
 */
@RestController
@RequestMapping("/api/users/{username}")
class CatalogueController {

    private final FindBuildableSetsUseCase findBuildableSets;
    private final FindCollaboratorsUseCase findCollaborators;
    private final PlanCustomBuildUseCase planCustomBuild;

    /**
     * Creates the controller.
     *
     * @param findBuildableSets the core question's use case
     * @param findCollaborators stretch goal 1's use case
     * @param planCustomBuild   stretch goal 2's use case
     */
    CatalogueController(FindBuildableSetsUseCase findBuildableSets,
                        FindCollaboratorsUseCase findCollaborators,
                        PlanCustomBuildUseCase planCustomBuild) {
        this.findBuildableSets = findBuildableSets;
        this.findCollaborators = findCollaborators;
        this.planCustomBuild = planCustomBuild;
    }

    /**
     * {@code GET /api/users/{username}/buildable-sets}: which sets can the user build on their own?
     *
     * @param username the catalogue username
     * @return 200 with the buildable sets (possibly none); 404 if the user doesn't exist
     */
    @GetMapping("/buildable-sets")
    BuildableSetsResponse buildableSets(@PathVariable String username) {
        List<SetResponse> sets = findBuildableSets.findBuildableSets(username).stream()
                .map(SetResponse::from)
                .toList();
        return new BuildableSetsResponse(username, sets.size(), sets);
    }

    /**
     * {@code GET /api/users/{username}/collaborators?set={name}}: who could the user pool pieces with?
     *
     * @param username the catalogue username
     * @param setName  the set to build, from the required {@code set} query parameter
     * @return 200 with the missing pieces and minimal collaborator groups; 404 if the user or set
     *         doesn't exist; 400 if {@code set} is missing
     */
    @GetMapping("/collaborators")
    CollaboratorsResponse collaborators(@PathVariable String username, @RequestParam("set") String setName) {
        return CollaboratorsResponse.from(username, setName, findCollaborators.findCollaborators(username, setName));
    }

    /**
     * {@code GET /api/users/{username}/custom-build?threshold=0.5}: the largest piece collection
     * that the given share of other users could build.
     *
     * @param username  the designer's catalogue username
     * @param threshold the share of other users who must be able to build it; defaults to 0.5
     * @return 200 with the pieces and the users able to build them; 404 if the user doesn't
     *         exist; 400 if the threshold isn't a number or is outside (0, 1]
     */
    @GetMapping("/custom-build")
    CustomBuildResponse customBuild(@PathVariable String username,
                                    @RequestParam(defaultValue = "0.5") double threshold) {
        return CustomBuildResponse.from(username, threshold, planCustomBuild.planCustomBuild(username, threshold));
    }
}
