package org.work.buildercatalogue.adapter.in.web;

import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.CollaborationResult;
import org.work.buildercatalogue.domain.model.CustomBuildResult;
import org.work.buildercatalogue.domain.model.Inventory;

import java.util.List;

/** JSON shapes returned by {@link CatalogueController}; domain objects are never serialised directly. */
final class CatalogueResponses {

    /** Holder for the response records only. */
    private CatalogueResponses() {
    }

    /**
     * One set in a response.
     *
     * @param name        the set name
     * @param setNumber   the catalogue set number
     * @param totalPieces the number of pieces needed, counted from the requirements
     */
    record SetResponse(String name, String setNumber, int totalPieces) {
        /**
         * Converts a domain set.
         *
         * @param set the domain set
         * @return its JSON shape
         */
        static SetResponse from(BrickSet set) {
            return new SetResponse(set.name(), set.setNumber(), set.requirements().totalCount());
        }
    }

    /**
     * Body of {@code /buildable-sets}.
     *
     * @param username the user asked about
     * @param count    how many sets they can build
     * @param sets     the buildable sets, sorted by name
     */
    record BuildableSetsResponse(String username, int count, List<SetResponse> sets) {
    }

    /**
     * One piece and its quantity.
     *
     * @param designId the design id
     * @param colour   the colour code
     * @param quantity how many
     */
    record PieceResponse(String designId, int colour, int quantity) {
        /**
         * Converts an inventory, sorted by design id then colour.
         *
         * @param inventory the pieces
         * @return one entry per distinct piece
         */
        static List<PieceResponse> from(Inventory inventory) {
            return inventory.asMap().entrySet().stream()
                    .map(e -> new PieceResponse(e.getKey().designId(), e.getKey().colourCode(), e.getValue()))
                    .toList();
        }
    }

    /**
     * Body of {@code /collaborators}.
     *
     * @param username           the user asked about
     * @param set                the set they want to build
     * @param canBuildAlone      whether nothing is missing
     * @param missingPieceCount  the total number of missing pieces
     * @param missingPieces      what is missing, per piece
     * @param collaboratorGroups the minimal groups of usernames who could supply it
     */
    record CollaboratorsResponse(String username,
                                 String set,
                                 boolean canBuildAlone,
                                 int missingPieceCount,
                                 List<PieceResponse> missingPieces,
                                 List<List<String>> collaboratorGroups) {
        /**
         * Converts a domain result.
         *
         * @param username the user asked about
         * @param set      the set name
         * @param result   the domain result
         * @return its JSON shape
         */
        static CollaboratorsResponse from(String username, String set, CollaborationResult result) {
            return new CollaboratorsResponse(username, set, result.canBuildAlone(),
                    result.missingPieces().totalCount(), PieceResponse.from(result.missingPieces()),
                    result.collaboratorGroups());
        }
    }

    /**
     * Body of {@code /custom-build}.
     *
     * @param username         the designer
     * @param threshold        the share of other users that was required
     * @param totalPieces      the total number of pieces in the collection
     * @param distinctPieces   the number of distinct (design, colour) pieces
     * @param otherUserCount   how many other users were considered
     * @param usersAbleToBuild who could build with exactly these pieces
     * @param pieces           the collection, per piece
     */
    record CustomBuildResponse(String username,
                               double threshold,
                               int totalPieces,
                               int distinctPieces,
                               int otherUserCount,
                               List<String> usersAbleToBuild,
                               List<PieceResponse> pieces) {
        /**
         * Converts a domain result.
         *
         * @param username  the designer
         * @param threshold the requested threshold
         * @param result    the domain result
         * @return its JSON shape
         */
        static CustomBuildResponse from(String username, double threshold, CustomBuildResult result) {
            return new CustomBuildResponse(username, threshold, result.pieces().totalCount(),
                    result.pieces().asMap().size(), result.otherUserCount(), result.usersAbleToBuild(),
                    PieceResponse.from(result.pieces()));
        }
    }
}
