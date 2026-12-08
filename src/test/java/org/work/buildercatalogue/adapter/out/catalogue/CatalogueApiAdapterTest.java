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
            expectJson("/api/user/by-username/brickfan35", "user-summary-brickfan35.json");
            expectJson("/api/user/by-id/" + BRICKFAN_ID, "user-detail-brickfan35.json");

            Optional<User> user = adapter.findByUsername("brickfan35");

            assertThat(user).hasValueSatisfying(u -> {
                assertThat(u.id()).isEqualTo(BRICKFAN_ID);
                assertThat(u.username()).isEqualTo("brickfan35");
                assertThat(u.inventory()).isEqualTo(BRICKFAN_INVENTORY);
            });
            server.verify();
        }

        /** The real API answers an unknown name with 403 and an HTML page, not 404. */
        @Test
        void unknownUsernameAnsweredWith403HtmlIsEmpty() {
            server.expect(requestTo(BASE + "/api/user/by-username/nobody"))
                    .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.TEXT_HTML).body(fixture("not-found.html")));

            assertThat(adapter.findByUsername("nobody")).isEmpty();
            server.verify();
        }

        @Test
        void unknownUsernameAnsweredWith404IsEmpty() {
            server.expect(requestTo(BASE + "/api/user/by-username/nobody")).andRespond(withStatus(HttpStatus.NOT_FOUND));

            assertThat(adapter.findByUsername("nobody")).isEmpty();
        }

        @Test
        void otherClientErrorsOnLookupPropagate() {
            server.expect(requestTo(BASE + "/api/user/by-username/bad")).andRespond(withStatus(HttpStatus.BAD_REQUEST));

            assertThatThrownBy(() -> adapter.findByUsername("bad")).isInstanceOf(HttpClientErrorException.BadRequest.class);
        }

        @Test
        void serverErrorsOnLookupPropagate() {
            server.expect(requestTo(BASE + "/api/user/by-username/brickfan35"))
                    .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

            assertThatThrownBy(() -> adapter.findByUsername("brickfan35")).isInstanceOf(HttpServerErrorException.class);
        }

        /** A 403 on a detail call means something is wrong, not "absent": it is not swallowed. */
        @Test
        void forbiddenOnDetailCallPropagates() {
            expectJson("/api/user/by-username/brickfan35", "user-summary-brickfan35.json");
            server.expect(requestTo(BASE + "/api/user/by-id/" + BRICKFAN_ID)).andRespond(withStatus(HttpStatus.FORBIDDEN));

            assertThatThrownBy(() -> adapter.findByUsername("brickfan35")).isInstanceOf(HttpClientErrorException.Forbidden.class);
        }

        @Test
        void findAllUsersFetchesEveryDetailAndKeepsApiOrder() {
            expectJson("/api/users", "users.json");
            expectJson("/api/user/by-id/" + BRICKFAN_ID, "user-detail-brickfan35.json");
            expectInline("/api/user/by-id/" + ARTIST_ID, """
                    {"id":"%s","username":"landscape-artist","collection":[
                      {"pieceId":"3024","variants":[{"color":"34","count":3}]}]}""".formatted(ARTIST_ID));

            List<User> users = adapter.findAllUsers();

            assertThat(users).extracting(User::username).containsExactly("brickfan35", "landscape-artist");
            assertThat(users.get(1).inventory()).isEqualTo(Inventory.builder().add("3024", 34, 3).build());
            server.verify();
        }

        /** Detail fetches run on virtual threads; their exceptions must surface unwrapped. */
        @Test
        void failingDetailFetchInParallelSurfacesTheOriginalException() {
            expectJson("/api/users", "users.json");
            expectJson("/api/user/by-id/" + BRICKFAN_ID, "user-detail-brickfan35.json");
            server.expect(requestTo(BASE + "/api/user/by-id/" + ARTIST_ID))
                    .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

            assertThatThrownBy(() -> adapter.findAllUsers()).isInstanceOf(HttpServerErrorException.class);
        }

        @Test
        void missingUserListIsTreatedAsEmpty() {
            expectInline("/api/users", "{}");

            assertThat(adapter.findAllUsers()).isEmpty();
        }

        @Test
        void emptyUserListBodyIsTreatedAsEmpty() {
            server.expect(requestTo(BASE + "/api/users")).andRespond(withSuccess());

            assertThat(adapter.findAllUsers()).isEmpty();
        }
    }

    @Nested
    class Sets {

        @Test
        void findByNameLooksUpTheIdThenMapsRequirements() {
            expectJson("/api/set/by-name/tropical-island", "set-summary-tropical-island.json");
            expectJson("/api/set/by-id/" + ISLAND_ID, "set-detail-tropical-island.json");

            Optional<BrickSet> set = adapter.findByName("tropical-island");

            // The API sends set colours as numbers ("material":152), unlike inventories.
            assertThat(set).hasValueSatisfying(s -> {
                assertThat(s.name()).isEqualTo("tropical-island");
                assertThat(s.setNumber()).isEqualTo("277XX");
                assertThat(s.requirements()).isEqualTo(Inventory.builder()
                        .add("4286", 152, 6).add("54200", 152, 6).add("3024", 34, 2).build());
            });
            server.verify();
        }

        @Test
        void unknownSetNameAnsweredWith403IsEmpty() {
            server.expect(requestTo(BASE + "/api/set/by-name/nothing"))
                    .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.TEXT_HTML).body(fixture("not-found.html")));

            assertThat(adapter.findByName("nothing")).isEmpty();
        }

        @Test
        void findAllSetsFetchesEveryDetail() {
            expectJson("/api/sets", "sets.json");
            expectJson("/api/set/by-id/" + ISLAND_ID, "set-detail-tropical-island.json");

            assertThat(adapter.findAllSets()).extracting(BrickSet::name).containsExactly("tropical-island");
            server.verify();
        }

        @Test
        void missingSetListIsTreatedAsEmpty() {
            expectInline("/api/sets", "{\"Sets\":null}");

            assertThat(adapter.findAllSets()).isEmpty();
        }

        @Test
        void emptySetListBodyIsTreatedAsEmpty() {
            server.expect(requestTo(BASE + "/api/sets")).andRespond(withSuccess());

            assertThat(adapter.findAllSets()).isEmpty();
        }
    }

    @Nested
    class Caching {

        @Test
        void eachUserDetailIsFetchedOnceAcrossCalls() {
            server.expect(twice(), requestTo(BASE + "/api/users"))
                    .andRespond(withSuccess(fixture("users.json"), MediaType.APPLICATION_JSON));
            server.expect(once(), requestTo(BASE + "/api/user/by-id/" + BRICKFAN_ID))
                    .andRespond(withSuccess(fixture("user-detail-brickfan35.json"), MediaType.APPLICATION_JSON));
            server.expect(once(), requestTo(BASE + "/api/user/by-id/" + ARTIST_ID))
                    .andRespond(withSuccess("{\"id\":\"%s\",\"username\":\"landscape-artist\",\"collection\":[]}"
                            .formatted(ARTIST_ID), MediaType.APPLICATION_JSON));
            server.expect(once(), requestTo(BASE + "/api/user/by-username/brickfan35"))
                    .andRespond(withSuccess(fixture("user-summary-brickfan35.json"), MediaType.APPLICATION_JSON));

            adapter.findAllUsers();
            adapter.findAllUsers();
            Optional<User> again = adapter.findByUsername("brickfan35");

            assertThat(again).map(User::inventory).hasValue(BRICKFAN_INVENTORY);
            server.verify();
        }

        @Test
        void eachSetDetailIsFetchedOnceAcrossCalls() {
            server.expect(twice(), requestTo(BASE + "/api/sets"))
                    .andRespond(withSuccess(fixture("sets.json"), MediaType.APPLICATION_JSON));
            server.expect(once(), requestTo(BASE + "/api/set/by-id/" + ISLAND_ID))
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
