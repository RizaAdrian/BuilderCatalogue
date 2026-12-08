package org.work.buildercatalogue.adapter.out.catalogue;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Records that mirror the catalogue API's JSON exactly. They never leave this adapter:
 * {@link CatalogueMapper} turns them into domain objects.
 */
final class CatalogueApiDtos {

    /** Holder for the DTO records only. */
    private CatalogueApiDtos() {
    }

    /**
     * {@code GET /api/users}.
     *
     * @param users the user summaries; JSON key {@code "Users"}
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record UserListResponse(@JsonProperty("Users") List<UserSummary> users) {
    }

    /**
     * A user without their collection, from the list and by-username endpoints.
     *
     * @param id         the user id
     * @param username   the username
     * @param location   a location code; unused
     * @param brickCount the total pieces owned; unused
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record UserSummary(String id, String username, String location, int brickCount) {
    }

    /**
     * {@code GET /api/user/by-id/{id}}. Note: the API sends a variant's colour as a string,
     * e.g. {@code "color":"155"}.
     *
     * @param id         the user id
     * @param username   the username
     * @param collection the pieces owned, grouped by design id
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record UserDetail(String id, String username, List<CollectionEntry> collection) {
    }

    /**
     * All colours a user owns of one design.
     *
     * @param pieceId  the design id
     * @param variants one entry per colour
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record CollectionEntry(String pieceId, List<Variant> variants) {
    }

    /**
     * How many of one design a user owns in one colour.
     *
     * @param color the colour code, as a string
     * @param count the quantity owned
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Variant(String color, int count) {
    }

    /**
     * {@code GET /api/sets}.
     *
     * @param sets the set summaries; JSON key {@code "Sets"}
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record SetListResponse(@JsonProperty("Sets") List<SetSummary> sets) {
    }

    /**
     * A set without its piece list, from the list and by-name endpoints.
     *
     * @param id          the set id
     * @param name        the set name
     * @param setNumber   the catalogue set number
     * @param totalPieces the total pieces needed; unused
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record SetSummary(String id, String name, String setNumber, int totalPieces) {
    }

    /**
     * {@code GET /api/set/by-id/{id}}.
     *
     * @param id        the set id
     * @param name      the set name
     * @param setNumber the catalogue set number
     * @param pieces    every piece the set needs
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record SetDetail(String id, String name, String setNumber, List<SetPiece> pieces) {
    }

    /**
     * One line of a set's piece list.
     *
     * @param part     which piece
     * @param quantity how many are needed
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record SetPiece(Part part, int quantity) {
    }

    /**
     * A piece in a set. Note: the API sends its colour as a number, e.g. {@code "material":152}.
     *
     * @param designId the design id; JSON key {@code "designID"}
     * @param material the colour code
     * @param partType the part type, e.g. "rigid"; unused
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Part(@JsonProperty("designID") String designId, int material, String partType) {
    }
}
