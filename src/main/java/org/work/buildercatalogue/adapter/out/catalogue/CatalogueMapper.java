package org.work.buildercatalogue.adapter.out.catalogue;

import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.SetDetail;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.UserDetail;
import org.work.buildercatalogue.domain.exception.InvalidCatalogueDataException;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.User;

import java.util.List;

/**
 * Translates API DTOs into domain objects, normalising colour codes to {@code int}.
 *
 * <p>Anything wrong with a record, whether the mapper or the domain rejects it, becomes an
 * {@link InvalidCatalogueDataException} naming the record, so bad catalogue data is never
 * mistaken for a bad request. Only the mapping is wrapped, nothing else.
 */
final class CatalogueMapper {

    private CatalogueMapper() {
    }

    /**
     * Maps a user detail response to a domain user. Colours arrive as strings and are parsed to int.
     * Missing collections or variants count as no pieces, and repeated pieces are summed.
     *
     * @param dto the API's user detail
     * @return the domain user with their full inventory
     * @throws InvalidCatalogueDataException if the record can't be mapped: a colour that is missing
     *                                       or not a number, or a piece or count the domain rejects
     */
    static User toUser(UserDetail dto) {
        try {
            Inventory.Builder inventory = Inventory.builder();
            for (var entry : nullSafe(dto.collection())) {
                for (var variant : nullSafe(entry.variants())) {
                    inventory.add(entry.pieceId(), parseColour(variant.color(), dto.username()), variant.count());
                }
            }
            return new User(dto.id(), dto.username(), inventory.build());
        } catch (IllegalArgumentException | IllegalStateException | NullPointerException e) {
            throw new InvalidCatalogueDataException("user", dto.id(), e);
        }
    }

    /**
     * Maps a set detail response to a domain set. Colours arrive as numbers already. A missing
     * piece list counts as no requirements, and repeated pieces are summed.
     *
     * @param dto the API's set detail
     * @return the domain set with its full requirements
     * @throws InvalidCatalogueDataException if the record can't be mapped: a piece without a part,
     *                                       or a piece or quantity the domain rejects
     */
    static BrickSet toBrickSet(SetDetail dto) {
        try {
            Inventory.Builder requirements = Inventory.builder();
            for (var piece : nullSafe(dto.pieces())) {
                requirements.add(piece.part().designId(), piece.part().material(), piece.quantity());
            }
            return new BrickSet(dto.id(), dto.name(), dto.setNumber(), requirements.build());
        } catch (IllegalArgumentException | IllegalStateException | NullPointerException e) {
            throw new InvalidCatalogueDataException("set", dto.id(), e);
        }
    }

    private static int parseColour(String colour, String username) {
        try {
            return Integer.parseInt(colour.trim());
        } catch (NumberFormatException | NullPointerException e) {
            throw new IllegalStateException(
                    "Unexpected colour code '" + colour + "' in inventory of user " + username, e);
        }
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}
