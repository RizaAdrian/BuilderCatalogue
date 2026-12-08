package org.work.buildercatalogue.adapter.in.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.work.buildercatalogue.adapter.in.web.CatalogueResponses.ColourSubstitutionsResponse;
import org.work.buildercatalogue.adapter.in.web.CatalogueResponses.SubstitutableSetResponse;
import org.work.buildercatalogue.application.port.in.FindColourSubstitutionsUseCase;

import java.util.List;

/**
 * Inbound REST adapter for stretch goal 3, colour substitution. It depends only on the inbound
 * use-case port. Errors are mapped by {@link GlobalExceptionHandler}: 404 for an unknown user,
 * 502 when the catalogue API fails.
 */
@RestController
@RequestMapping("/api/users/{username}")
class ColourSubstitutionController {

    private final FindColourSubstitutionsUseCase findColourSubstitutions;

    /**
     * Creates the controller.
     *
     * @param findColourSubstitutions stretch goal 3's use case
     */
    ColourSubstitutionController(FindColourSubstitutionsUseCase findColourSubstitutions) {
        this.findColourSubstitutions = findColourSubstitutions;
    }

    /**
     * {@code GET /api/users/{username}/colour-substitutions}: which extra sets could the user build
     * by swapping colours, and which colours change?
     *
     * @param username the catalogue username
     * @return 200 with the sets and their changed colours (possibly none); 404 if the user doesn't exist
     */
    @GetMapping("/colour-substitutions")
    ColourSubstitutionsResponse colourSubstitutions(@PathVariable String username) {
        List<SubstitutableSetResponse> sets = findColourSubstitutions.findColourSubstitutions(username).stream()
                .map(SubstitutableSetResponse::from)
                .toList();
        return new ColourSubstitutionsResponse(username, sets.size(), sets);
    }
}
