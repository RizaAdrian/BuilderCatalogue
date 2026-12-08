package org.work.buildercatalogue.domain.model;

import java.util.Objects;

/**
 * A piece is identified by its shape (design id) and its colour (material code).
 * Two pieces with the same design id but different colours are different pieces.
 *
 * @param designId   the piece's design id, e.g. "3023" for a 1 x 2 plate
 * @param colourCode the colour (material) code, as listed by the catalogue's colours endpoint
 */
public record Piece(String designId, int colourCode) implements Comparable<Piece> {

    /**
     * Validates the design id.
     *
     * @throws NullPointerException     if {@code designId} is null
     * @throws IllegalArgumentException if {@code designId} is blank
     */
    public Piece {
        Objects.requireNonNull(designId, "designId");
        if (designId.isBlank()) {
            throw new IllegalArgumentException("designId must not be blank");
        }
    }

    /**
     * Orders pieces by design id, then by colour code, so listings are stable and readable.
     *
     * @param other the piece to compare with
     * @return negative, zero or positive as this piece sorts before, equal to or after {@code other}
     */
    @Override
    public int compareTo(Piece other) {
        int byDesign = designId.compareTo(other.designId);
        return byDesign != 0 ? byDesign : Integer.compare(colourCode, other.colourCode);
    }
}
