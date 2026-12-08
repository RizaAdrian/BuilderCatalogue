package org.work.buildercatalogue;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end tests: a real HTTP request reaches the running application (random port) and travels through
 * controller, use case, domain and API adapter to an in-process WireMock catalogue over real HTTP.
 *
 * <p>WireMock serves a recorded snapshot of the live catalogue from {@code src/test/resources/e2e-catalogue}. It
 * reproduces the upstream quirks (403 HTML for unknown names and ids) and, in the {@code NetworkFailures} group,
 * slow, reset and garbled answers, and records whose data the domain rejects. WireMock answers on Jetty platform
 * threads, so the application's parallel by-id calls arrive concurrently. Request counts come from WireMock's
 * request journal.
 * Nothing inside the application is mocked. The application cache lives as long as the Spring context, so
 * tests do not depend on execution order; failure cases use their own usernames for that reason.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CatalogueEndToEndTest {

    private static final String FIXTURES = "e2e-catalogue/";
    private static final String NOT_FOUND_HTML = "catalogue/not-found.html";
    /** A username whose {@code by-username} lookup makes the catalogue answer 500. */
    private static final String BROKEN_USER = "broken-user";
    /** A set name whose {@code by-name} lookup makes the catalogue answer 500. */
    private static final String BROKEN_SET = "broken-set";
    /** A username whose {@code by-username} lookup answers after the application's read timeout. */
    private static final String SLOW_USER = "slow-user";
    /** A username whose {@code by-username} lookup resets the connection. */
    private static final String RESET_USER = "reset-user";
    /** A username whose {@code by-username} lookup answers 200 with a body that is not JSON. */
    private static final String GARBLED_USER = "garbled-user";
    /** A username whose {@code by-username} lookup sends a corrupt chunked response. */
    private static final String CHUNK_USER = "chunk-user";
    /** A username whose detail record has a colour that is not a number. */
    private static final String BAD_COLOUR_USER = "bad-colour-user";
    /** A username whose detail record has a negative piece count. */
    private static final String NEGATIVE_COUNT_USER = "negative-count-user";
    private static final String INVALID_DATA_DETAIL = "The catalogue API returned invalid data";
    private static final String STUB_ERROR_TEXT = "stub-secret-failure-details";
    private static final String GARBLED_BODY = "{this is not json <html>";
    private static final String CATALOGUE_USERS = "/api/users";
    private static final String CATALOGUE_SETS = "/api/sets";
    private static final String USER_BY_ID_PREFIX = "/api/user/by-id/";
    private static final String SET_BY_ID_PREFIX = "/api/set/by-id/";
    private static final String USER_BY_USERNAME_PREFIX = "/api/user/by-username/";
    private static final String SET_BY_NAME_PREFIX = "/api/set/by-name/";
    private static final String SET_BY_ID_PATTERN = SET_BY_ID_PREFIX + ".*";
    private static final String USER_BY_ID_PATTERN = USER_BY_ID_PREFIX + ".*";

    private static final String USERS_ENDPOINT = "/api/users/";
    private static final String BUILDABLE_SETS = "/buildable-sets";
    private static final String COLLABORATORS = "/collaborators";
    private static final String CUSTOM_BUILD = "/custom-build";
    private static final String COLOUR_SUBSTITUTIONS = "/colour-substitutions";
    private static final String SET_PARAM = "?set=";
    private static final String THRESHOLD_PARAM = "?threshold=";

    private static final String BRICKFAN = "brickfan35";
    private static final String LANDSCAPE_ARTIST = "landscape-artist";
    private static final String MEGABUILDER = "megabuilder99";
    private static final String DR_CROCODILE = "dr_crocodile";
    private static final String UNKNOWN_USER = "nobody-here";
    private static final String TROPICAL_ISLAND = "tropical-island";
    private static final String UNKNOWN_SET = "no-such-set";
    private static final String UNAVAILABLE_DETAIL = "The catalogue API is unavailable";
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration SLOW_DELAY = Duration.ofSeconds(6);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final WireMockServer WIREMOCK = startCatalogue();

    @LocalServerPort
    private int port;

    /**
     * Points the application at the WireMock catalogue and shortens its read timeout so the slow case stays fast.
     *
     * @param registry the property registry
     */
    @DynamicPropertySource
    static void catalogueProperties(DynamicPropertyRegistry registry) {
        registry.add("catalogue.api.base-url", () -> "http://localhost:" + WIREMOCK.port());
        registry.add("catalogue.api.read-timeout", READ_TIMEOUT::toString);
    }

    @AfterAll
    static void stopCatalogue() {
        WIREMOCK.stop();
    }

    // ---------------------------------------------------------------- stub catalogue

    /**
     * Starts WireMock on a free port and registers every route of the recorded snapshot.
     *
     * @return the running server
     */
    private static WireMockServer startCatalogue() {
        WireMockServer server = new WireMockServer(options().dynamicPort());
        server.start();
        registerSnapshotRoutes(server);
        registerFailureRoutes(server);
        // Lowest priority: anything not stubbed above is unknown to the live catalogue, which answers 403 HTML.
        server.stubFor(any(anyUrl()).atPriority(10).willReturn(createForbiddenHtmlResponse()));
        return server;
    }

    /**
     * Registers the list endpoints, a by-username / by-name route per list entry, and a by-id route per fixture.
     *
     * @param server the server to register the routes on
     */
    private static void registerSnapshotRoutes(WireMockServer server) {
        String users = resource(FIXTURES + "users.json");
        String sets = resource(FIXTURES + "sets.json");
        server.stubFor(WireMock.get(urlPathEqualTo(CATALOGUE_USERS)).willReturn(createJsonResponse(users)));
        server.stubFor(WireMock.get(urlPathEqualTo(CATALOGUE_SETS)).willReturn(createJsonResponse(sets)));
        registerEntries(server, users, "Users", "username", USER_BY_USERNAME_PREFIX, USER_BY_ID_PREFIX, "user/");
        registerEntries(server, sets, "Sets", "name", SET_BY_NAME_PREFIX, SET_BY_ID_PREFIX, "set/");
    }

    /**
     * Registers, for each entry of a list file, the lookup route that returns the entry and the by-id route that
     * returns the entry's detail fixture.
     *
     * @param server the server to register the routes on
     * @param listJson the content of the list file
     * @param listField the name of the JSON array in the file
     * @param lookupField the entry field the live lookup endpoint matches on
     * @param lookupPrefix the lookup path up to the value
     * @param byIdPrefix the by-id path up to the id
     * @param detailFolder the fixture folder holding {@code <id>.json}, ending with a slash
     */
    private static void registerEntries(WireMockServer server, String listJson, String listField, String lookupField,
                                        String lookupPrefix, String byIdPrefix, String detailFolder) {
        for (JsonNode entry : JSON.readTree(listJson).get(listField)) {
            String id = entry.get("id").asString();
            server.stubFor(WireMock.get(urlPathEqualTo(lookupPrefix + entry.get(lookupField).asString()))
                    .willReturn(createJsonResponse(entry.toString())));
            String detail = resourceOrNull(FIXTURES + detailFolder + id + ".json");
            if (detail != null) {
                server.stubFor(WireMock.get(urlPathEqualTo(byIdPrefix + id)).willReturn(createJsonResponse(detail)));
            }
        }
    }

    /**
     * Registers the routes that fail: a 500, a slow answer, a connection reset and two kinds of garbled answer.
     *
     * @param server the server to register the routes on
     */
    private static void registerFailureRoutes(WireMockServer server) {
        server.stubFor(WireMock.get(urlPathEqualTo(USER_BY_USERNAME_PREFIX + BROKEN_USER))
                .willReturn(createServerErrorResponse()));
        server.stubFor(WireMock.get(urlPathEqualTo(SET_BY_NAME_PREFIX + BROKEN_SET))
                .willReturn(createServerErrorResponse()));
        // The late answer is a real user's summary, so without a read timeout the request would succeed.
        server.stubFor(WireMock.get(urlPathEqualTo(USER_BY_USERNAME_PREFIX + SLOW_USER))
                .willReturn(createJsonResponse(
                        findListEntry(resource(FIXTURES + "users.json"), "Users", "username", BRICKFAN))
                        .withFixedDelay((int) SLOW_DELAY.toMillis())));
        server.stubFor(WireMock.get(urlPathEqualTo(USER_BY_USERNAME_PREFIX + RESET_USER))
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
        server.stubFor(WireMock.get(urlPathEqualTo(USER_BY_USERNAME_PREFIX + GARBLED_USER))
                .willReturn(createJsonResponse(GARBLED_BODY)));
        server.stubFor(WireMock.get(urlPathEqualTo(USER_BY_USERNAME_PREFIX + CHUNK_USER))
                .willReturn(aResponse().withFault(Fault.MALFORMED_RESPONSE_CHUNK)));
        registerInvalidUser(server, BAD_COLOUR_USER, "{\"color\":\"" + STUB_ERROR_TEXT + "\",\"count\":1}");
        registerInvalidUser(server, NEGATIVE_COUNT_USER, "{\"color\":\"5\",\"count\":-1}");
    }

    /**
     * Registers a user whose summary is valid but whose detail record holds one bad variant.
     *
     * @param server the server to register the routes on
     * @param username the username, also used to build the id
     * @param variantJson the JSON of the single variant in the user's collection
     */
    private static void registerInvalidUser(WireMockServer server, String username, String variantJson) {
        String id = username + "-id";
        server.stubFor(WireMock.get(urlPathEqualTo(USER_BY_USERNAME_PREFIX + username)).willReturn(createJsonResponse(
                "{\"id\":\"%s\",\"username\":\"%s\",\"location\":\"x\",\"brickCount\":1}".formatted(id, username))));
        server.stubFor(WireMock.get(urlPathEqualTo(USER_BY_ID_PREFIX + id)).willReturn(createJsonResponse(
                "{\"id\":\"%s\",\"username\":\"%s\",\"collection\":[{\"pieceId\":\"3005\",\"variants\":[%s]}]}"
                        .formatted(id, username, variantJson))));
    }

    /**
     * Finds one entry of a list file by the value of one of its fields.
     *
     * @param listJson the content of the list file
     * @param listField the name of the JSON array in the file
     * @param field the entry field to match on
     * @param value the value to look for
     * @return the matching entry as JSON text
     * @throws IllegalArgumentException if no entry matches
     */
    private static String findListEntry(String listJson, String listField, String field, String value) {
        for (JsonNode entry : JSON.readTree(listJson).get(listField)) {
            if (value.equals(entry.get(field).asString())) {
                return entry.toString();
            }
        }
        throw new IllegalArgumentException("No entry with " + field + "=" + value + " in " + listField);
    }

    /**
     * Builds a 200 response with a JSON body.
     *
     * @param body the JSON text
     * @return the response definition
     */
    private static ResponseDefinitionBuilder createJsonResponse(String body) {
        return aResponse().withStatus(200).withHeader("Content-Type", "application/json").withBody(body);
    }

    /**
     * Builds the 403 HTML page the live catalogue sends for unknown names and ids.
     *
     * @return the response definition
     */
    private static ResponseDefinitionBuilder createForbiddenHtmlResponse() {
        return aResponse().withStatus(403).withHeader("Content-Type", "text/html")
                .withBody(resource(NOT_FOUND_HTML));
    }

    /**
     * Builds a 500 response whose body holds the secret error text.
     *
     * @return the response definition
     */
    private static ResponseDefinitionBuilder createServerErrorResponse() {
        return aResponse().withStatus(500).withHeader("Content-Type", "text/plain").withBody(STUB_ERROR_TEXT);
    }

    /**
     * Reads a test resource that must exist.
     *
     * @param name the classpath resource name
     * @return the content as UTF-8 text
     * @throws IllegalStateException if the resource is missing or unreadable
     */
    private static String resource(String name) {
        String content = resourceOrNull(name);
        if (content == null) {
            throw new IllegalStateException("Missing test resource " + name);
        }
        return content;
    }

    /**
     * Reads a test resource that may not exist.
     *
     * @param name the classpath resource name
     * @return the content as UTF-8 text, or {@code null} if there is no such resource
     * @throws IllegalStateException if the resource cannot be read
     */
    private static String resourceOrNull(String name) {
        try (InputStream in = CatalogueEndToEndTest.class.getClassLoader().getResourceAsStream(name)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Lists the catalogue requests, recorded in WireMock's journal, whose path matches the regular expression.
     *
     * @param pathRegex the regular expression for the request path
     * @return the matching requests in arrival order
     */
    private static List<LoggedRequest> findStubRequests(String pathRegex) {
        return WIREMOCK.findAll(getRequestedFor(urlPathMatching(pathRegex)));
    }

    // ---------------------------------------------------------------- application client

    /**
     * Sends a GET to the running application.
     *
     * @param pathAndQuery the path and query string
     * @return the raw response
     * @throws Exception if the request fails or times out
     */
    private HttpResponse<String> get(String pathAndQuery) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + pathAndQuery))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Sends a GET, asserts status 200 and parses the JSON body.
     *
     * @param pathAndQuery the path and query string
     * @return the parsed JSON body
     * @throws Exception if the request fails or times out
     */
    private JsonNode getOk(String pathAndQuery) throws Exception {
        HttpResponse<String> response = get(pathAndQuery);
        assertThat(response.statusCode()).isEqualTo(200);
        return JSON.readTree(response.body());
    }

    /**
     * Converts a JSON array of strings to a list.
     *
     * @param array the JSON array
     * @return the string values in order
     */
    private static List<String> texts(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(n -> values.add(n.asString()));
        return values;
    }

    // ---------------------------------------------------------------- the four answers

    @Nested
    class Answers {

        @Test
        void brickfan35CanBuildCarWashCastawayAndUndersea() throws Exception {
            JsonNode body = getOk(USERS_ENDPOINT + BRICKFAN + BUILDABLE_SETS);

            assertThat(body.get("count").asInt()).isEqualTo(3);
            List<String> names = new ArrayList<>();
            body.get("sets").forEach(set -> names.add(set.get("name").asString()));
            assertThat(names).containsExactly("car-wash", "castaway", "undersea-monster");
        }

        @Test
        void landscapeArtistNeedsSpaceman77ForTropicalIsland() throws Exception {
            JsonNode body = getOk(USERS_ENDPOINT + LANDSCAPE_ARTIST + COLLABORATORS + SET_PARAM + TROPICAL_ISLAND);

            assertThat(body.get("canBuildAlone").asBoolean()).isFalse();
            assertThat(body.get("missingPieceCount").asInt()).isEqualTo(60);
            assertThat(body.get("collaboratorGroups")).hasSize(1);
            assertThat(texts(body.get("collaboratorGroups").get(0))).containsExactly("spaceman77");
        }

        @Test
        void megabuilder99LargestBuildIs423PiecesForFiveUsers() throws Exception {
            JsonNode body = getOk(USERS_ENDPOINT + MEGABUILDER + CUSTOM_BUILD + THRESHOLD_PARAM + "0.5");

            assertThat(body.get("totalPieces").asInt()).isEqualTo(423);
            assertThat(body.get("distinctPieces").asInt()).isEqualTo(109);
            assertThat(body.get("otherUserCount").asInt()).isEqualTo(10);
            assertThat(texts(body.get("usersAbleToBuild")))
                    .containsExactly("arts-n-bricks", "captain-pieces", "dr_crocodile", "technical-spike", "wizard13");
        }

        @Test
        void drCrocodileCanBuildCoffeeBarBySubstitutingFourColours() throws Exception {
            JsonNode body = getOk(USERS_ENDPOINT + DR_CROCODILE + COLOUR_SUBSTITUTIONS);

            assertThat(body.get("count").asInt()).isEqualTo(1);
            JsonNode set = body.get("sets").get(0);
            assertThat(set.get("name").asString()).isEqualTo("coffee-bar");
            assertThat(set.get("setNumber").asString()).isEqualTo("625XX");
            assertThat(set.get("totalPieces").asInt()).isEqualTo(450);
            List<String> changes = new ArrayList<>();
            set.get("substitutions").forEach(c -> changes.add(c.get("from").asInt() + "->" + c.get("to").asInt()));
            assertThat(changes).containsExactly("1->2", "2->9", "4->1", "8->5");
        }
    }

    // ---------------------------------------------------------------- errors

    @Nested
    class Errors {

        @Test
        void unknownUserIsNotFoundEvenThoughTheCatalogueAnswers403() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + UNKNOWN_USER + BUILDABLE_SETS);

            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
            assertThat(JSON.readTree(response.body()).get("detail").asString())
                    .isEqualTo("User not found: " + UNKNOWN_USER);
        }

        @ParameterizedTest
        @ValueSource(strings = {
                USERS_ENDPOINT + UNKNOWN_USER + COLOUR_SUBSTITUTIONS,
                USERS_ENDPOINT + UNKNOWN_USER + COLLABORATORS + SET_PARAM + TROPICAL_ISLAND,
                USERS_ENDPOINT + UNKNOWN_USER + CUSTOM_BUILD + THRESHOLD_PARAM + "0.5"})
        void unknownUserIsNotFoundOnEveryEndpoint(String pathAndQuery) throws Exception {
            HttpResponse<String> response = get(pathAndQuery);

            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(JSON.readTree(response.body()).get("detail").asString())
                    .isEqualTo("User not found: " + UNKNOWN_USER);
        }

        @Test
        void unknownSetIsNotFound() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + BRICKFAN + COLLABORATORS + SET_PARAM + UNKNOWN_SET);

            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(JSON.readTree(response.body()).get("detail").asString()).isEqualTo("Set not found: " + UNKNOWN_SET);
        }

        @Test
        void missingSetParameterIsBadRequest() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + BRICKFAN + COLLABORATORS);

            assertThat(response.statusCode()).isEqualTo(400);
            assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
            JsonNode body = JSON.readTree(response.body());
            assertThat(body.get("status").asInt()).isEqualTo(400);
            assertThat(body.get("detail").asString()).isEqualTo("Required query parameter 'set' is missing");
        }

        @Test
        void thresholdAboveOneIsBadRequest() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + MEGABUILDER + CUSTOM_BUILD + THRESHOLD_PARAM + "1.5");

            assertThat(response.statusCode()).isEqualTo(400);
            assertThat(JSON.readTree(response.body()).get("detail").asString())
                    .isEqualTo("threshold must be in (0, 1], was 1.5");
        }

        @Test
        void catalogueFailureIsBadGatewayWithoutUpstreamDetails() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + BROKEN_USER + BUILDABLE_SETS);

            assertThat(response.statusCode()).isEqualTo(502);
            assertThat(JSON.readTree(response.body()).get("detail").asString())
                    .isEqualTo(UNAVAILABLE_DETAIL);
            assertThat(response.body()).doesNotContain(STUB_ERROR_TEXT);
        }

        @Test
        void catalogueFailureOnSetLookupIsBadGatewayWithoutUpstreamDetails() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + BRICKFAN + COLLABORATORS + SET_PARAM + BROKEN_SET);

            assertThat(response.statusCode()).isEqualTo(502);
            assertThat(JSON.readTree(response.body()).get("detail").asString())
                    .isEqualTo(UNAVAILABLE_DETAIL);
            assertThat(response.body()).doesNotContain(STUB_ERROR_TEXT);
        }
    }

    // ---------------------------------------------------------------- network failures

    @Nested
    class NetworkFailures {

        @Test
        void slowCatalogueIsBadGatewayAfterTheReadTimeout() throws Exception {
            long start = System.nanoTime();
            HttpResponse<String> response = get(USERS_ENDPOINT + SLOW_USER + BUILDABLE_SETS);
            Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

            assertBadGatewayWithoutDetails(response);
            assertThat(elapsed).isGreaterThanOrEqualTo(READ_TIMEOUT).isLessThan(SLOW_DELAY);
        }

        @Test
        void connectionResetByCatalogueIsBadGateway() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + RESET_USER + BUILDABLE_SETS);

            assertBadGatewayWithoutDetails(response);
        }

        @Test
        void invalidJsonFromCatalogueIsBadGateway() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + GARBLED_USER + BUILDABLE_SETS);

            assertBadGatewayWithoutDetails(response);
            assertThat(response.body()).doesNotContain(GARBLED_BODY);
        }

        @Test
        void malformedChunkFromCatalogueIsBadGateway() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + CHUNK_USER + BUILDABLE_SETS);

            assertBadGatewayWithoutDetails(response);
        }

        @Test
        void malformedColourFromCatalogueIsBadGateway() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + BAD_COLOUR_USER + BUILDABLE_SETS);

            assertInvalidDataWithoutDetails(response);
        }

        @Test
        void negativeCountFromCatalogueIsBadGateway() throws Exception {
            HttpResponse<String> response = get(USERS_ENDPOINT + NEGATIVE_COUNT_USER + BUILDABLE_SETS);

            assertInvalidDataWithoutDetails(response);
            assertThat(response.body()).doesNotContain("Negative count");
        }

        /**
         * Asserts a 502 problem response for invalid catalogue data that names no upstream detail.
         *
         * @param response the application's response
         */
        private void assertInvalidDataWithoutDetails(HttpResponse<String> response) {
            assertThat(response.statusCode()).isEqualTo(502);
            assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
            assertThat(JSON.readTree(response.body()).get("detail").asString()).isEqualTo(INVALID_DATA_DETAIL);
            assertThat(response.body()).doesNotContain(STUB_ERROR_TEXT);
        }

        /**
         * Asserts a 502 problem response that names no upstream detail.
         *
         * @param response the application's response
         */
        private void assertBadGatewayWithoutDetails(HttpResponse<String> response) {
            assertThat(response.statusCode()).isEqualTo(502);
            assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
            assertThat(JSON.readTree(response.body()).get("detail").asString()).isEqualTo(UNAVAILABLE_DETAIL);
            assertThat(response.body()).doesNotContain(STUB_ERROR_TEXT);
        }
    }

    // ---------------------------------------------------------------- caching

    @Nested
    class Caching {

        @Test
        void repeatedRequestDoesNotFetchSetDetailsAgain() throws Exception {
            getOk(USERS_ENDPOINT + BRICKFAN + BUILDABLE_SETS);
            int afterFirst = findStubRequests(SET_BY_ID_PATTERN).size();

            getOk(USERS_ENDPOINT + BRICKFAN + BUILDABLE_SETS);

            assertThat(afterFirst).isPositive();
            assertThat(findStubRequests(SET_BY_ID_PATTERN).size()).isEqualTo(afterFirst);
        }

        @Test
        void repeatedRequestDoesNotFetchUserDetailsAgain() throws Exception {
            getOk(USERS_ENDPOINT + BRICKFAN + BUILDABLE_SETS);
            int afterFirst = findStubRequests(USER_BY_ID_PATTERN).size();

            getOk(USERS_ENDPOINT + BRICKFAN + BUILDABLE_SETS);

            assertThat(afterFirst).isPositive();
            assertThat(findStubRequests(USER_BY_ID_PATTERN).size()).isEqualTo(afterFirst);
        }

        @Test
        void everySetDetailIsFetchedAtMostOnce() throws Exception {
            getOk(USERS_ENDPOINT + BRICKFAN + BUILDABLE_SETS);
            getOk(USERS_ENDPOINT + DR_CROCODILE + COLOUR_SUBSTITUTIONS);

            Map<String, Long> fetchesPerUrl = findStubRequests(SET_BY_ID_PATTERN).stream()
                    .collect(Collectors.groupingBy(LoggedRequest::getUrl, Collectors.counting()));
            assertThat(fetchesPerUrl.values()).isNotEmpty().allMatch(count -> count == 1L);
        }
    }
}
