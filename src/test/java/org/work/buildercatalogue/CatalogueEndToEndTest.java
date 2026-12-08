package org.work.buildercatalogue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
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
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end tests: a real HTTP request reaches the running application (random port) and travels through
 * controller, use case, domain and API adapter to a stub catalogue server over real HTTP.
 *
 * <p>The stub is a JDK {@link HttpServer} serving a recorded snapshot of the live catalogue from
 * {@code src/test/resources/e2e-catalogue}. It reproduces the upstream quirks (403 HTML for unknown names).
 * It answers on its own pool of platform threads, so the application's parallel by-id calls arrive
 * concurrently. (Virtual threads would share the JVM's carrier threads with the application, whose by-id calls
 * block inside {@code ConcurrentHashMap.computeIfAbsent} and pin them, which would starve the stub.)
 * Nothing inside the application is mocked. The application cache lives as long as the Spring context, so
 * tests do not depend on execution order.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CatalogueEndToEndTest {

    private static final String FIXTURES = "e2e-catalogue/";
    private static final String NOT_FOUND_HTML = "catalogue/not-found.html";
    /** A username whose {@code by-username} lookup makes the stub answer 500. */
    private static final String BROKEN_USER = "broken-user";
    /** A set name whose {@code by-name} lookup makes the stub answer 500. */
    private static final String BROKEN_SET = "broken-set";
    private static final String STUB_ERROR_TEXT = "stub-secret-failure-details";
    private static final String SET_BY_ID_PREFIX = "/api/set/by-id/";
    private static final String USER_BY_ID_PREFIX = "/api/user/by-id/";
    private static final String USER_BY_USERNAME_PREFIX = "/api/user/by-username/";
    private static final String SET_BY_NAME_PREFIX = "/api/set/by-name/";
    private static final Pattern UUID_PATTERN =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final Map<String, AtomicInteger> REQUEST_COUNTS = new ConcurrentHashMap<>();
    private static final ExecutorService STUB_EXECUTOR = Executors.newCachedThreadPool();
    private static final HttpServer STUB = startStub();

    @LocalServerPort
    private int port;

    /**
     * Points the application at the stub catalogue.
     *
     * @param registry the property registry
     */
    @DynamicPropertySource
    static void catalogueProperties(DynamicPropertyRegistry registry) {
        registry.add("catalogue.api.base-url", () -> "http://localhost:" + STUB.getAddress().getPort());
    }

    /** Stops the stub catalogue and its executor. */
    @AfterAll
    static void stopStub() {
        STUB.stop(0);
        STUB_EXECUTOR.shutdownNow();
    }

    // ---------------------------------------------------------------- stub catalogue

    /**
     * A canned answer of the stub catalogue.
     *
     * @param status      the HTTP status
     * @param contentType the {@code Content-Type} header value
     * @param body        the response body
     */
    private record StubResponse(int status, String contentType, String body) {

        /**
         * Creates a 200 response with a JSON body.
         *
         * @param body the JSON text
         * @return the response
         */
        static StubResponse json(String body) {
            return new StubResponse(200, "application/json", body);
        }

        /**
         * Creates the 403 HTML page the live catalogue sends for unknown names and ids.
         *
         * @return the response
         */
        static StubResponse forbiddenHtml() {
            return new StubResponse(403, "text/html", resource(NOT_FOUND_HTML));
        }

        /**
         * Creates a 500 response whose body holds the secret error text.
         *
         * @return the response
         */
        static StubResponse serverError() {
            return new StubResponse(500, "text/plain", STUB_ERROR_TEXT);
        }
    }

    /**
     * Starts the stub catalogue on a free port. It serves requests on a pool of platform threads, so the application's
     * parallel by-id calls really arrive at the same time.
     *
     * @return the running server
     * @throws IllegalStateException if the server cannot be started
     */
    private static HttpServer startStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", CatalogueEndToEndTest::handle);
            server.setExecutor(STUB_EXECUTOR);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot start the stub catalogue", e);
        }
    }

    /**
     * Serves one stub request and counts it by path.
     *
     * @param exchange the incoming exchange
     * @throws IOException if the response cannot be written
     */
    private static void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            REQUEST_COUNTS.computeIfAbsent(path, p -> new AtomicInteger()).incrementAndGet();
            respond(exchange, route(path));
        }
    }

    /**
     * Maps a catalogue path to its answer.
     *
     * @param path the request path
     * @return the 200 JSON answer, the 500 answer for the broken user or set, or the 403 HTML page for
     *         anything unknown
     */
    private static StubResponse route(String path) {
        if (path.equals("/api/users")) {
            return StubResponse.json(resource(FIXTURES + "users.json"));
        }
        if (path.equals("/api/sets")) {
            return StubResponse.json(resource(FIXTURES + "sets.json"));
        }
        if (path.equals(USER_BY_USERNAME_PREFIX + BROKEN_USER) || path.equals(SET_BY_NAME_PREFIX + BROKEN_SET)) {
            return StubResponse.serverError();
        }
        String body = null;
        if (path.startsWith(USER_BY_USERNAME_PREFIX)) {
            body = summaryByField("users.json", "Users", "username", path.substring(USER_BY_USERNAME_PREFIX.length()));
        } else if (path.startsWith(SET_BY_NAME_PREFIX)) {
            body = summaryByField("sets.json", "Sets", "name", path.substring(SET_BY_NAME_PREFIX.length()));
        } else if (path.startsWith(USER_BY_ID_PREFIX)) {
            body = optionalResource(FIXTURES + "user/", path.substring(USER_BY_ID_PREFIX.length()));
        } else if (path.startsWith(SET_BY_ID_PREFIX)) {
            body = optionalResource(FIXTURES + "set/", path.substring(SET_BY_ID_PREFIX.length()));
        }
        return body == null ? StubResponse.forbiddenHtml() : StubResponse.json(body);
    }

    /**
     * Finds the list entry whose field equals the value, as the live by-username / by-name endpoints do.
     *
     * @param file      the fixture file holding the list
     * @param listField the name of the JSON array in the file
     * @param field     the entry field to compare
     * @param value     the wanted value
     * @return the entry as JSON, or {@code null} if there is none
     */
    private static String summaryByField(String file, String listField, String field, String value) {
        for (JsonNode entry : JSON.readTree(resource(FIXTURES + file)).get(listField)) {
            if (entry.get(field).asString().equals(value)) {
                return entry.toString();
            }
        }
        return null;
    }

    /**
     * Reads the fixture {@code <directory><id>.json} for an id taken from the request path. Only ids that match
     * the UUID pattern are looked up (an allow-list), so a crafted path cannot reach other test resources;
     * any other id counts as unknown. This guards the test stub only, it is not a production concern.
     *
     * @param directory the fixture directory, ending with a slash
     * @param id        the id from the request path
     * @return the file content, or {@code null} if the id is malformed or has no fixture
     */
    private static String optionalResource(String directory, String id) {
        return UUID_PATTERN.matcher(id).matches() ? resourceOrNull(directory + id + ".json") : null;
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
     * Writes a stub answer to the exchange.
     *
     * @param exchange the exchange to answer
     * @param response the status, content type and body to send
     * @throws IOException if the response cannot be written
     */
    private static void respond(HttpExchange exchange, StubResponse response) throws IOException {
        byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", response.contentType());
        exchange.sendResponseHeaders(response.status(), bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    /**
     * Counts the stub requests whose path starts with the prefix.
     *
     * @param prefix the path prefix
     * @return the number of requests received so far
     */
    private static int stubRequestsStartingWith(String prefix) {
        return REQUEST_COUNTS.entrySet().stream()
                .filter(e -> e.getKey().startsWith(prefix))
                .mapToInt(e -> e.getValue().get())
                .sum();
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
            JsonNode body = getOk("/api/users/brickfan35/buildable-sets");

            assertThat(body.get("count").asInt()).isEqualTo(3);
            List<String> names = new ArrayList<>();
            body.get("sets").forEach(set -> names.add(set.get("name").asString()));
            assertThat(names).containsExactly("car-wash", "castaway", "undersea-monster");
        }

        @Test
        void landscapeArtistNeedsSpaceman77ForTropicalIsland() throws Exception {
            JsonNode body = getOk("/api/users/landscape-artist/collaborators?set=tropical-island");

            assertThat(body.get("canBuildAlone").asBoolean()).isFalse();
            assertThat(body.get("missingPieceCount").asInt()).isEqualTo(60);
            assertThat(body.get("collaboratorGroups")).hasSize(1);
            assertThat(texts(body.get("collaboratorGroups").get(0))).containsExactly("spaceman77");
        }

        @Test
        void megabuilder99LargestBuildIs423PiecesForFiveUsers() throws Exception {
            JsonNode body = getOk("/api/users/megabuilder99/custom-build?threshold=0.5");

            assertThat(body.get("totalPieces").asInt()).isEqualTo(423);
            assertThat(body.get("distinctPieces").asInt()).isEqualTo(109);
            assertThat(body.get("otherUserCount").asInt()).isEqualTo(10);
            assertThat(texts(body.get("usersAbleToBuild")))
                    .containsExactly("arts-n-bricks", "captain-pieces", "dr_crocodile", "technical-spike", "wizard13");
        }

        @Test
        void drCrocodileCanBuildCoffeeBarBySubstitutingFourColours() throws Exception {
            JsonNode body = getOk("/api/users/dr_crocodile/colour-substitutions");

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
            HttpResponse<String> response = get("/api/users/nobody-here/buildable-sets");

            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
            assertThat(JSON.readTree(response.body()).get("detail").asString()).isEqualTo("User not found: nobody-here");
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "/api/users/nobody-here/colour-substitutions",
                "/api/users/nobody-here/collaborators?set=tropical-island",
                "/api/users/nobody-here/custom-build?threshold=0.5"})
        void unknownUserIsNotFoundOnEveryEndpoint(String pathAndQuery) throws Exception {
            HttpResponse<String> response = get(pathAndQuery);

            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(JSON.readTree(response.body()).get("detail").asString()).isEqualTo("User not found: nobody-here");
        }

        @Test
        void unknownSetIsNotFound() throws Exception {
            HttpResponse<String> response = get("/api/users/brickfan35/collaborators?set=no-such-set");

            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(JSON.readTree(response.body()).get("detail").asString()).isEqualTo("Set not found: no-such-set");
        }

        @Test
        void missingSetParameterIsBadRequest() throws Exception {
            HttpResponse<String> response = get("/api/users/brickfan35/collaborators");

            assertThat(response.statusCode()).isEqualTo(400);
            assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
            JsonNode body = JSON.readTree(response.body());
            assertThat(body.get("status").asInt()).isEqualTo(400);
            assertThat(body.get("detail").asString()).isEqualTo("Required query parameter 'set' is missing");
        }

        @Test
        void thresholdAboveOneIsBadRequest() throws Exception {
            HttpResponse<String> response = get("/api/users/megabuilder99/custom-build?threshold=1.5");

            assertThat(response.statusCode()).isEqualTo(400);
            assertThat(JSON.readTree(response.body()).get("detail").asString())
                    .isEqualTo("threshold must be in (0, 1], was 1.5");
        }

        @Test
        void catalogueFailureIsBadGatewayWithoutUpstreamDetails() throws Exception {
            HttpResponse<String> response = get("/api/users/" + BROKEN_USER + "/buildable-sets");

            assertThat(response.statusCode()).isEqualTo(502);
            assertThat(JSON.readTree(response.body()).get("detail").asString())
                    .isEqualTo("The catalogue API is unavailable");
            assertThat(response.body()).doesNotContain(STUB_ERROR_TEXT);
        }

        @Test
        void catalogueFailureOnSetLookupIsBadGatewayWithoutUpstreamDetails() throws Exception {
            HttpResponse<String> response = get("/api/users/brickfan35/collaborators?set=" + BROKEN_SET);

            assertThat(response.statusCode()).isEqualTo(502);
            assertThat(JSON.readTree(response.body()).get("detail").asString())
                    .isEqualTo("The catalogue API is unavailable");
            assertThat(response.body()).doesNotContain(STUB_ERROR_TEXT);
        }
    }

    // ---------------------------------------------------------------- caching

    @Nested
    class Caching {

        @Test
        void repeatedRequestDoesNotFetchSetDetailsAgain() throws Exception {
            getOk("/api/users/brickfan35/buildable-sets");
            int afterFirst = stubRequestsStartingWith(SET_BY_ID_PREFIX);

            getOk("/api/users/brickfan35/buildable-sets");

            assertThat(afterFirst).isPositive();
            assertThat(stubRequestsStartingWith(SET_BY_ID_PREFIX)).isEqualTo(afterFirst);
        }

        @Test
        void repeatedRequestDoesNotFetchUserDetailsAgain() throws Exception {
            getOk("/api/users/brickfan35/buildable-sets");
            int afterFirst = stubRequestsStartingWith(USER_BY_ID_PREFIX);

            getOk("/api/users/brickfan35/buildable-sets");

            assertThat(afterFirst).isPositive();
            assertThat(stubRequestsStartingWith(USER_BY_ID_PREFIX)).isEqualTo(afterFirst);
        }

        @Test
        void everySetDetailIsFetchedAtMostOnce() throws Exception {
            getOk("/api/users/brickfan35/buildable-sets");
            getOk("/api/users/dr_crocodile/colour-substitutions");

            assertThat(REQUEST_COUNTS.entrySet().stream()
                    .filter(e -> e.getKey().startsWith(SET_BY_ID_PREFIX))
                    .map(e -> e.getValue().get()))
                    .isNotEmpty()
                    .allMatch(count -> count == 1);
        }
    }
}
