package org.work.buildercatalogue.adapter.out.catalogue;

import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.SetDetail;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.SetListResponse;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.SetSummary;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.UserDetail;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.UserListResponse;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.UserSummary;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Thin HTTP client for the catalogue API: one method per endpoint, no business logic. */
class CatalogueApiClient {

    private final RestClient restClient;

    /**
     * Creates the client.
     *
     * @param restClient a client whose base URL points at the catalogue API
     */
    CatalogueApiClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * Fetches {@code GET /api/users}.
     *
     * @return every user summary; empty if the response has no list
     * @throws org.springframework.web.client.RestClientException on any HTTP or conversion error
     */
    List<UserSummary> fetchUsers() {
        UserListResponse response = restClient.get().uri("/api/users").retrieve().body(UserListResponse.class);
        return response == null || response.users() == null ? List.of() : response.users();
    }

    /**
     * Fetches {@code GET /api/user/by-username/{username}}.
     *
     * @param username the username to look up
     * @return the user summary, or empty if the API answers 403 or 404 (it uses 403 for unknown names)
     * @throws org.springframework.web.client.RestClientException on any other HTTP or conversion error
     */
    Optional<UserSummary> fetchUserByUsername(String username) {
        return lookup(() -> restClient.get()
                .uri("/api/user/by-username/{username}", username)
                .retrieve().body(UserSummary.class));
    }

    /**
     * Fetches {@code GET /api/user/by-id/{id}}, including the user's full collection.
     *
     * @param id a user id obtained from the API
     * @return the user detail
     * @throws org.springframework.web.client.RestClientException on any HTTP or conversion error,
     *         including 403: an id from the API itself is expected to exist
     */
    UserDetail fetchUserById(String id) {
        return restClient.get().uri("/api/user/by-id/{id}", id).retrieve().body(UserDetail.class);
    }

    /**
     * Fetches {@code GET /api/sets}.
     *
     * @return every set summary; empty if the response has no list
     * @throws org.springframework.web.client.RestClientException on any HTTP or conversion error
     */
    List<SetSummary> fetchSets() {
        SetListResponse response = restClient.get().uri("/api/sets").retrieve().body(SetListResponse.class);
        return response == null || response.sets() == null ? List.of() : response.sets();
    }

    /**
     * Fetches {@code GET /api/set/by-name/{name}}.
     *
     * @param name the set name to look up
     * @return the set summary, or empty if the API answers 403 or 404 (it uses 403 for unknown names)
     * @throws org.springframework.web.client.RestClientException on any other HTTP or conversion error
     */
    Optional<SetSummary> fetchSetByName(String name) {
        return lookup(() -> restClient.get()
                .uri("/api/set/by-name/{name}", name)
                .retrieve().body(SetSummary.class));
    }

    /**
     * Fetches {@code GET /api/set/by-id/{id}}, including the set's piece list.
     *
     * @param id a set id obtained from the API
     * @return the set detail
     * @throws org.springframework.web.client.RestClientException on any HTTP or conversion error,
     *         including 403: an id from the API itself is expected to exist
     */
    SetDetail fetchSetById(String id) {
        return restClient.get().uri("/api/set/by-id/{id}", id).retrieve().body(SetDetail.class);
    }

    /** The API answers an unknown name with 403 (an HTML page), not 404, so both mean "not found". */
    private static <T> Optional<T> lookup(Supplier<T> call) {
        try {
            return Optional.ofNullable(call.get());
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND || e.getStatusCode() == HttpStatus.FORBIDDEN) {
                return Optional.empty();
            }
            throw e;
        }
    }
}
