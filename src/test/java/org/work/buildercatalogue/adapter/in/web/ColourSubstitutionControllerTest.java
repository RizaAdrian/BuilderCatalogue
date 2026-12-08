package org.work.buildercatalogue.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClientException;
import org.work.buildercatalogue.application.port.in.FindColourSubstitutionsUseCase;
import org.work.buildercatalogue.domain.exception.UserNotFoundException;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.ColourSubstitution;
import org.work.buildercatalogue.domain.model.Inventory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The real colour-substitution controller and exception advice over a stubbed use case. */
class ColourSubstitutionControllerTest {

    private static final String COLOUR_SUBSTITUTIONS_URL = "/api/users/{username}/colour-substitutions";
    private static final String DR_CROCODILE = "dr_crocodile";
    private static final String UNKNOWN_USER = "nobody";
    private static final String UNAVAILABLE_DETAIL = "The catalogue API is unavailable";

    private static final int RED = 5;
    private static final int GREEN = 6;
    private static final int BLUE = 7;
    private static final int YELLOW = 24;

    private static final BrickSet CAR_WASH = new BrickSet("cw-id", "car-wash", "242XX",
            Inventory.builder().add("3023", BLUE, 4).add("4286", GREEN, 2).build());
    private static final BrickSet TREE_HOUSE = new BrickSet("th-id", "tree-house", "100XX",
            Inventory.builder().add("3005", RED, 3).build());

    private FindColourSubstitutionsUseCase useCase =
            username -> List.of(new ColourSubstitution(CAR_WASH, Map.of(BLUE, RED, GREEN, GREEN)));

    private MockMvc mvc() {
        return MockMvcBuilders
                .standaloneSetup(new ColourSubstitutionController(useCase))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsTheSetsWithCountAndPieceTotals() throws Exception {
        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, DR_CROCODILE))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.username").value(DR_CROCODILE))
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.sets[0].name").value("car-wash"))
                .andExpect(jsonPath("$.sets[0].setNumber").value("242XX"))
                .andExpect(jsonPath("$.sets[0].totalPieces").value(6))
                .andExpect(jsonPath("$.sets[0].substitutions[0].from").value(BLUE))
                .andExpect(jsonPath("$.sets[0].substitutions[0].to").value(RED));
    }

    @Test
    void keptColoursAreAbsentFromSubstitutions() throws Exception {
        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, DR_CROCODILE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sets[0].substitutions.length()").value(1))
                .andExpect(jsonPath("$.sets[0].substitutions[?(@.from == " + GREEN + ")]").isEmpty());
    }

    @Test
    void substitutionsAreSortedByFromColour() throws Exception {
        useCase = username -> List.of(new ColourSubstitution(CAR_WASH,
                Map.of(YELLOW, RED, BLUE, GREEN, RED, YELLOW)));

        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, DR_CROCODILE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sets[0].substitutions.length()").value(3))
                .andExpect(jsonPath("$.sets[0].substitutions[0].from").value(RED))
                .andExpect(jsonPath("$.sets[0].substitutions[0].to").value(YELLOW))
                .andExpect(jsonPath("$.sets[0].substitutions[1].from").value(BLUE))
                .andExpect(jsonPath("$.sets[0].substitutions[1].to").value(GREEN))
                .andExpect(jsonPath("$.sets[0].substitutions[2].from").value(YELLOW))
                .andExpect(jsonPath("$.sets[0].substitutions[2].to").value(RED));
    }

    @Test
    void setWithAnIdentitySchemeAppearsWithEmptySubstitutions() throws Exception {
        useCase = username -> List.of(new ColourSubstitution(CAR_WASH, Map.of(BLUE, BLUE, GREEN, GREEN)));

        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, DR_CROCODILE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.sets[0].name").value("car-wash"))
                .andExpect(jsonPath("$.sets[0].substitutions").isArray())
                .andExpect(jsonPath("$.sets[0].substitutions").isEmpty());
    }

    @Test
    void setsKeepTheUseCaseOrder() throws Exception {
        useCase = username -> List.of(
                new ColourSubstitution(TREE_HOUSE, Map.of(RED, BLUE)),
                new ColourSubstitution(CAR_WASH, Map.of(BLUE, RED)));

        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, DR_CROCODILE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.sets[0].name").value("tree-house"))
                .andExpect(jsonPath("$.sets[1].name").value("car-wash"));
    }

    @Test
    void emptyResultIsAnEmptyListNotAnError() throws Exception {
        useCase = username -> List.of();

        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, DR_CROCODILE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.sets").isArray())
                .andExpect(jsonPath("$.sets").isEmpty());
    }

    @Test
    void passesTheUsernamePathVariableToTheUseCase() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        useCase = username -> {
            seen.set(username);
            return List.of();
        };

        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, DR_CROCODILE)).andExpect(status().isOk());

        assertThat(seen.get()).isEqualTo(DR_CROCODILE);
    }

    @Test
    void unknownUserIs404ProblemDetail() throws Exception {
        useCase = username -> {
            throw new UserNotFoundException(username);
        };

        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, UNKNOWN_USER))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("User not found: " + UNKNOWN_USER));
    }

    @Test
    void catalogueFailureIs502ProblemDetailWithoutUpstreamText() throws Exception {
        useCase = username -> {
            throw new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR, "upstream stack trace");
        };

        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, DR_CROCODILE))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.detail").value(UNAVAILABLE_DETAIL))
                .andExpect(content().string(not(containsString("upstream stack trace"))));
    }

    @Test
    void genericCatalogueClientFailureIs502() throws Exception {
        useCase = username -> {
            throw new RestClientException("Error while extracting response");
        };

        mvc().perform(get(COLOUR_SUBSTITUTIONS_URL, DR_CROCODILE))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value(UNAVAILABLE_DETAIL))
                .andExpect(content().string(not(containsString("Error while extracting response"))));
    }
}
