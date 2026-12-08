package org.work.buildercatalogue.adapter.out.catalogue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.User;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.twice;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.HttpMethod.GET;

/**
 * The adapter against a mocked HTTP server serving trimmed real API responses
 * ({@code src/test/resources/catalogue/}). The JSON conversion is the real one the app uses.
 */
class CatalogueApiAdapterTest {

    private static final String BASE = "https://catalogue.test";
    private static final String USERS = "/api/users";
    private static final String SETS = "/api/sets";
    private static final String USER_BY_USERNAME = "/api/user/by-username/";
    private static final String USER_BY_ID = "/api/user/by-id/";
    private static final String SET_BY_NAME = "/api/set/by-name/";
    private static final String SET_BY_ID = "/api/set/by-id/";

    private static final String BRICKFAN = "brickfan35";
    private static final String LANDSCAPE_ARTIST = "landscape-artist";
    private static final String UNKNOWN_USER = "nobody";
    private static final String TROPICAL_ISLAND = "tropical-island";
    private static final String UNKNOWN_SET = "nothing";
    private static final String BRICKFAN_ID = "6d6bc9f2-a762-4a30-8d9a-52cf8d8373fc";
    private static final String ARTIST_ID = "220053f6-8a3a-45b1-8291-a59845c2b1df";
    private static final String ISLAND_ID = "7ca16979-a1be-4a39-8a68-8f8cd4d23b5a";

    /** brickfan35's trimmed inventory. The API sends these colours as strings ("155"). */
    private static final Inventory BRICKFAN_INVENTORY = Inventory.builder()
            .add("3710", 155, 9).add("3710", 152, 7)
            .add("3005", 2, 15).add("3005", 155, 7)
            .build();

    private MockRestServiceServer server;
    private CatalogueApiAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
        adapter = CatalogueApiAdapter.create(builder.build());
    }

    @Nested
    class Users {

        @Test
        void findByUsernameLooksUpTheIdThenMapsTheFullInventory() {
            expectJson(USER_BY_USERNAME + BRICKFAN, "user-summary-brickfan35.json");
            expectJson(USER_BY_ID + BRICKFAN_ID, "user-detail-brickfan35.json");

            Optional<User> user = adapter.findByUsername(BRICKFAN);

            assertThat(user).hasValueSatisfying(u -> {
                assertThat(u.id()).isEqualTo(BRICKFAN_ID);
                assertThat(u.username()).isEqualTo(BRICKFAN);
                assertThat(u.inventory()).isEqualTo(BRICKFAN_INVENTORY);
            });
            server.verify();
        }

        /** The real API answers an unknown name with 403 and an HTML page, not 404. */
        @Test
        void unknownUsernameAnsweredWith403HtmlIsEmpty() {
            server.expect(requestTo(BASE + USER_BY_USERNAME + UNKNOWN_USER))
                    .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.TEXT_HTML).body(fixture("not-found.html")));

            assertThat(adapter.findByUsername(UNKNOWN_USER)).isEmpty();
            server.verify();
        }

        @Test
        void unknownUsernameAnsweredWith404IsEmpty() {
            server.expect(requestTo(BASE + USER_BY_USERNAME + UNKNOWN_USER)).andRespond(withStatus(HttpStatus.NOT_FOUND));

            assertThat(adapter.findByUsername(UNKNOWN_USER)).isEmpty();
        }

        @Test
        void otherClientErrorsOnLookupPropagate() {
            server.expect(requestTo(BASE + USER_BY_USERNAME + "bad")).andRespond(withStatus(HttpStatus.BAD_REQUEST));

            assertThatThrownBy(() -> adapter.findByUsername("bad")).isInstanceOf(HttpClientErrorException.BadRequest.class);
        }

        @Test
        void serverErrorsOnLookupPropagate() {
            server.expect(requestTo(BASE + USER_BY_USERNAME + BRICKFAN))
                    .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

            assertThatThrownBy(() -> adapter.findByUsername(BRICKFAN)).isInstanceOf(HttpServerErrorException.class);
        }

        /** A 403 on a detail call means something is wrong, not "absent": it is not swallowed. */
        @Test
        void forbiddenOnDetailCallPropagates() {
            expectJson(USER_BY_USERNAME + BRICKFAN, "user-summary-brickfan35.json");
            server.expect(requestTo(BASE + USER_BY_ID + BRICKFAN_ID)).andRespond(withStatus(HttpStatus.FORBIDDEN));

            assertThatThrownBy(() -> adapter.findByUsername(BRICKFAN)).isInstanceOf(HttpClientErrorException.Forbidden.class);
        }

        @Test
        void findAllUsersFetchesEveryDetailAndKeepsApiOrder() {
            expectJson(USERS, "users.json");
            expectJson(USER_BY_ID + BRICKFAN_ID, "user-detail-brickfan35.json");
            expectInline(USER_BY_ID + ARTIST_ID, """
                    {"id":"%s","username":"landscape-artist","collection":[
                      {"pieceId":"3024","variants":[{"color":"34","count":3}]}]}""".formatted(ARTIST_ID));

            List<User> users = adapter.findAllUsers();

            assertThat(users).extracting(User::username).containsExactly(BRICKFAN, LANDSCAPE_ARTIST);
            assertThat(users.get(1).inventory()).isEqualTo(Inventory.builder().add("3024", 34, 3).build());
            server.verify();
        }

        /** Detail fetches run on virtual threads; their exceptions must surface unwrapped. */
        @Test
        void failingDetailFetchInParallelSurfacesTheOriginalException() {
            expectJson(USERS, "users.json");
            expectJson(USER_BY_ID + BRICKFAN_ID, "user-detail-brickfan35.json");
            server.expect(requestTo(BASE + USER_BY_ID + ARTIST_ID))
                    .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

            assertThatThrownBy(() -> adapter.findAllUsers()).isInstanceOf(HttpServerErrorException.class);
        }

        @Test
        void missingUserListIsTreatedAsEmpty() {
            expectInline(USERS, "{}");

            assertThat(adapter.findAllUsers()).isEmpty();
        }

        @Test
        void emptyUserListBodyIsTreatedAsEmpty() {
            server.expect(requestTo(BASE + USERS)).andRespond(withSuccess());

            assertThat(adapter.findAllUsers()).isEmpty();
        }
    }

    @Nested
    class Sets {

        @Test
        void findByNameLooksUpTheIdThenMapsRequirements() {
            expectJson(SET_BY_NAME + TROPICAL_ISLAND, "set-summary-tropical-island.json");
            expectJson(SET_BY_ID + ISLAND_ID, "set-detail-tropical-island.json");

            Optional<BrickSet> set = adapter.findByName(TROPICAL_ISLAND);

            // The API sends set colours as numbers ("material":152), unlike inventories.
            assertThat(set).hasValueSatisfying(s -> {
                assertThat(s.name()).isEqualTo(TROPICAL_ISLAND);
                assertThat(s.setNumber()).isEqualTo("277XX");
                assertThat(s.requirements()).isEqualTo(Inventory.builder()
                        .add("4286", 152, 6).add("54200", 152, 6).add("3024", 34, 2).build());
            });
            server.verify();
        }

        @Test
        void unknownSetNameAnsweredWith403IsEmpty() {
            server.expect(requestTo(BASE + SET_BY_NAME + UNKNOWN_SET))
                    .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.TEXT_HTML).body(fixture("not-found.html")));

            assertThat(adapter.findByName(UNKNOWN_SET)).isEmpty();
        }

        @Test
        void findAllSetsFetchesEveryDetail() {
            expectJson(SETS, "sets.json");
            expectJson(SET_BY_ID + ISLAND_ID, "set-detail-tropical-island.json");

            assertThat(adapter.findAllSets()).extracting(BrickSet::name).containsExactly(TROPICAL_ISLAND);
            server.verify();
        }

        @Test
        void missingSetListIsTreatedAsEmpty() {
            expectInline(SETS, "{\"Sets\":null}");

            assertThat(adapter.findAllSets()).isEmpty();
        }

        @Test
        void emptySetListBodyIsTreatedAsEmpty() {
            server.expect(requestTo(BASE + SETS)).andRespond(withSuccess());

            assertThat(adapter.findAllSets()).isEmpty();
        }
    }

    @Nested
    class Caching {

        @Test
        void eachUserDetailIsFetchedOnceAcrossCalls() {
            server.expect(twice(), requestTo(BASE + USERS))
                    .andRespond(withSuccess(fixture("users.json"), MediaType.APPLICATION_JSON));
            server.expect(once(), requestTo(BASE + USER_BY_ID + BRICKFAN_ID))
                    .andRespond(withSuccess(fixture("user-detail-brickfan35.json"), MediaType.APPLICATION_JSON));
            server.expect(once(), requestTo(BASE + USER_BY_ID + ARTIST_ID))
                    .andRespond(withSuccess("{\"id\":\"%s\",\"username\":\"landscape-artist\",\"collection\":[]}"
                            .formatted(ARTIST_ID), MediaType.APPLICATION_JSON));
            server.expect(once(), requestTo(BASE + USER_BY_USERNAME + BRICKFAN))
                    .andRespond(withSuccess(fixture("user-summary-brickfan35.json"), MediaType.APPLICATION_JSON));

            adapter.findAllUsers();
            adapter.findAllUsers();
            Optional<User> again = adapter.findByUsername(BRICKFAN);

            assertThat(again).map(User::inventory).hasValue(BRICKFAN_INVENTORY);
            server.verify();
        }

        @Test
        void eachSetDetailIsFetchedOnceAcrossCalls() {
            server.expect(twice(), requestTo(BASE + SETS))
                    .andRespond(withSuccess(fixture("sets.json"), MediaType.APPLICATION_JSON));
            server.expect(once(), requestTo(BASE + SET_BY_ID + ISLAND_ID))
                    .andRespond(withSuccess(fixture("set-detail-tropical-island.json"), MediaType.APPLICATION_JSON));

            adapter.findAllSets();
            adapter.findAllSets();

            server.verify();
        }
    }

    private void expectJson(String path, String fixtureName) {
        server.expect(requestTo(BASE + path)).andExpect(method(GET))
                .andRespond(withSuccess(fixture(fixtureName), MediaType.APPLICATION_JSON));
    }

    private void expectInline(String path, String json) {
        server.expect(requestTo(BASE + path)).andExpect(method(GET))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    private static String fixture(String name) {
        try (InputStream in = CatalogueApiAdapterTest.class.getResourceAsStream("/catalogue/" + name)) {
            if (in == null) {
                throw new IllegalArgumentException("Missing fixture: " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
