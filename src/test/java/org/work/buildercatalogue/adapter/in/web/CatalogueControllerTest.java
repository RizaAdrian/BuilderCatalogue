package org.work.buildercatalogue.adapter.in.web;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.work.buildercatalogue.application.port.in.FindBuildableSetsUseCase;
import org.work.buildercatalogue.application.port.in.FindCollaboratorsUseCase;
import org.work.buildercatalogue.application.port.in.PlanCustomBuildUseCase;
import org.work.buildercatalogue.domain.exception.SetNotFoundException;
import org.work.buildercatalogue.domain.exception.UserNotFoundException;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.CollaborationResult;
import org.work.buildercatalogue.domain.model.CustomBuildResult;
import org.work.buildercatalogue.domain.model.Inventory;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The real controller and exception advice over stubbed use cases (each port has one method, so lambdas). */
class CatalogueControllerTest {

    private static final BrickSet CAR_WASH = new BrickSet("cw-id", "car-wash", "242XX",
            Inventory.builder().add("3023", 7, 4).add("4286", 5, 2).build());

    private FindBuildableSetsUseCase buildable = username -> List.of(CAR_WASH);
    private FindCollaboratorsUseCase collaborators = (username, set) -> new CollaborationResult(
            Inventory.builder().add("4286", 5, 2).add("3023", 7, 1).build(),
            List.of(List.of("alice"), List.of("bob")));
    private PlanCustomBuildUseCase customBuild = (username, threshold) -> new CustomBuildResult(
            Inventory.builder().add("3023", 7, 3).add("3005", 1, 2).build(), List.of("alice", "bob"), 10);

    private MockMvc mvc() {
        return MockMvcBuilders
                .standaloneSetup(new CatalogueController(buildable, collaborators, customBuild))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    class BuildableSets {

        @Test
        void returnsTheSetsWithCountAndPieceTotals() throws Exception {
            mvc().perform(get("/api/users/brickfan35/buildable-sets"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.username").value("brickfan35"))
                    .andExpect(jsonPath("$.count").value(1))
                    .andExpect(jsonPath("$.sets[0].name").value("car-wash"))
                    .andExpect(jsonPath("$.sets[0].setNumber").value("242XX"))
                    .andExpect(jsonPath("$.sets[0].totalPieces").value(6));
        }

        @Test
        void emptyResultIsAnEmptyListNotAnError() throws Exception {
            buildable = username -> List.of();

            mvc().perform(get("/api/users/brickfan35/buildable-sets"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.count").value(0))
                    .andExpect(jsonPath("$.sets").isEmpty());
        }

        @Test
        void unknownUserIs404ProblemDetail() throws Exception {
            buildable = username -> {
                throw new UserNotFoundException(username);
            };

            mvc().perform(get("/api/users/nobody/buildable-sets"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.detail").value("User not found: nobody"));
        }
    }

    @Nested
    class Collaborators {

        @Test
        void returnsMissingPiecesSortedAndTheGroups() throws Exception {
            mvc().perform(get("/api/users/landscape-artist/collaborators").param("set", "tropical-island"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("landscape-artist"))
                    .andExpect(jsonPath("$.set").value("tropical-island"))
                    .andExpect(jsonPath("$.canBuildAlone").value(false))
                    .andExpect(jsonPath("$.missingPieceCount").value(3))
                    .andExpect(jsonPath("$.missingPieces[0].designId").value("3023"))
                    .andExpect(jsonPath("$.missingPieces[0].colour").value(7))
                    .andExpect(jsonPath("$.missingPieces[0].quantity").value(1))
                    .andExpect(jsonPath("$.missingPieces[1].designId").value("4286"))
                    .andExpect(jsonPath("$.collaboratorGroups[0][0]").value("alice"))
                    .andExpect(jsonPath("$.collaboratorGroups[1][0]").value("bob"));
        }

        @Test
        void passesTheSetQueryParameterThrough() throws Exception {
            AtomicReference<String> seen = new AtomicReference<>();
            collaborators = (username, set) -> {
                seen.set(username + "/" + set);
                return new CollaborationResult(Inventory.empty(), List.of());
            };

            mvc().perform(get("/api/users/landscape-artist/collaborators").param("set", "tropical-island"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.canBuildAlone").value(true));
            assertThat(seen.get()).isEqualTo("landscape-artist/tropical-island");
        }

        @Test
        void unknownSetIs404ProblemDetail() throws Exception {
            collaborators = (username, set) -> {
                throw new SetNotFoundException(set);
            };

            mvc().perform(get("/api/users/landscape-artist/collaborators").param("set", "nothing"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value("Set not found: nothing"));
        }

        @Test
        void missingSetParameterIs400ProblemDetail() throws Exception {
            mvc().perform(get("/api/users/landscape-artist/collaborators"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.detail").value("Required query parameter 'set' is missing"));
        }
    }

    @Nested
    class CustomBuild {

        @Test
        void returnsPiecesTotalsAndUsers() throws Exception {
            mvc().perform(get("/api/users/megabuilder99/custom-build").param("threshold", "0.5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("megabuilder99"))
                    .andExpect(jsonPath("$.threshold").value(0.5))
                    .andExpect(jsonPath("$.totalPieces").value(5))
                    .andExpect(jsonPath("$.distinctPieces").value(2))
                    .andExpect(jsonPath("$.otherUserCount").value(10))
                    .andExpect(jsonPath("$.usersAbleToBuild[1]").value("bob"))
                    .andExpect(jsonPath("$.pieces[0].designId").value("3005"));
        }

        @Test
        void thresholdDefaultsToHalf() throws Exception {
            AtomicReference<Double> seen = new AtomicReference<>();
            customBuild = (username, threshold) -> {
                seen.set(threshold);
                return new CustomBuildResult(Inventory.empty(), List.of(), 0);
            };

            mvc().perform(get("/api/users/megabuilder99/custom-build")).andExpect(status().isOk());

            assertThat(seen.get()).isEqualTo(0.5);
        }

        @Test
        void nonNumericThresholdIs400ProblemDetailWithoutExceptionText() throws Exception {
            mvc().perform(get("/api/users/megabuilder99/custom-build").param("threshold", "half"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.detail").value("Invalid value for parameter 'threshold'"))
                    .andExpect(jsonPath("$.detail").value(not(containsString("For input string"))));
        }

        @Test
        void outOfRangeThresholdRejectedBelowIs400ProblemDetail() throws Exception {
            customBuild = (username, threshold) -> {
                throw new IllegalArgumentException("threshold must be in (0, 1], was " + threshold);
            };

            mvc().perform(get("/api/users/megabuilder99/custom-build").param("threshold", "2"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value(containsString("threshold must be in (0, 1]")));
        }
    }

    /** Pins current behaviour behind the findings in audit 08. */
    @Nested
    class KnownLimitations {

        /** Any IllegalArgumentException becomes 400, even one caused by bad upstream data rather than the request. */
        @Test
        void anyIllegalArgumentExceptionBecomes400() throws Exception {
            buildable = username -> {
                throw new IllegalArgumentException("designId must not be blank");
            };

            mvc().perform(get("/api/users/brickfan35/buildable-sets"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("designId must not be blank"));
        }
    }

    @Nested
    class UpstreamFailures {

        @Test
        void catalogueServerErrorIs502ProblemDetail() throws Exception {
            buildable = username -> {
                throw new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR, "upstream stack trace");
            };

            mvc().perform(get("/api/users/brickfan35/buildable-sets"))
                    .andExpect(status().isBadGateway())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(502))
                    .andExpect(jsonPath("$.detail").value("The catalogue API is unavailable"));
        }

        @Test
        void catalogueTimeoutIs502ProblemDetail() throws Exception {
            customBuild = (username, threshold) -> {
                throw new ResourceAccessException("Read timed out");
            };

            mvc().perform(get("/api/users/megabuilder99/custom-build"))
                    .andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.detail").value("The catalogue API is unavailable"));
        }

        @Test
        void catalogueFailureResponseDoesNotLeakUpstreamText() throws Exception {
            buildable = username -> {
                throw new HttpServerErrorException(HttpStatus.INTERNAL_SERVER_ERROR, "upstream stack trace");
            };

            mvc().perform(get("/api/users/brickfan35/buildable-sets"))
                    .andExpect(status().isBadGateway())
                    .andExpect(content().string(not(containsString("upstream stack trace"))));
        }

        /** Only 403/404 on a by-name lookup mean "not found"; any other upstream 4xx is the API failing us. */
        @ParameterizedTest
        @ValueSource(ints = {400, 401, 429})
        void catalogueClientErrorStatusIs502NotForwarded(int upstreamStatus) throws Exception {
            buildable = username -> {
                throw HttpClientErrorException.create(HttpStatus.valueOf(upstreamStatus), "upstream said no",
                        HttpHeaders.EMPTY, new byte[0], null);
            };

            mvc().perform(get("/api/users/brickfan35/buildable-sets"))
                    .andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.detail").value("The catalogue API is unavailable"));
        }

        @Test
        void collaboratorsEndpointMapsCatalogueFailureTo502() throws Exception {
            collaborators = (username, set) -> {
                throw new ResourceAccessException("Connection refused");
            };

            mvc().perform(get("/api/users/landscape-artist/collaborators").param("set", "tropical-island"))
                    .andExpect(status().isBadGateway())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value("The catalogue API is unavailable"));
        }

        /** E.g. a response body that cannot be converted. */
        @Test
        void genericCatalogueClientFailureIs502() throws Exception {
            buildable = username -> {
                throw new RestClientException("Error while extracting response");
            };

            mvc().perform(get("/api/users/brickfan35/buildable-sets"))
                    .andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.detail").value("The catalogue API is unavailable"));
        }
    }
}
