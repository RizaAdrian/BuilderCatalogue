package org.work.buildercatalogue.domain.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * An immutable multiset of pieces: how many of each (design, colour) pair there are.
 * Used both for what a user owns and for what a set requires.
 * Entries with a zero count are never stored.
 */
public final class Inventory {

    private static final Inventory EMPTY = new Inventory(Map.of());

    private final Map<Piece, Integer> counts;

    private Inventory(Map<Piece, Integer> counts) {
        this.counts = counts;
    }

    /**
     * Returns the inventory holding no pieces.
     *
     * @return the shared empty inventory
     */
    public static Inventory empty() {
        return EMPTY;
    }

    /**
     * Creates an inventory from piece counts. The map is copied; zero counts are dropped.
     *
     * @param counts quantity per piece; must not contain negative values
     * @return an inventory holding the positive counts
     * @throws IllegalArgumentException if any count is negative
     */
    public static Inventory of(Map<Piece, Integer> counts) {
        Map<Piece, Integer> copy = new HashMap<>();
        counts.forEach((piece, count) -> {
            if (count < 0) {
                throw new IllegalArgumentException("Negative count for " + piece + ": " + count);
            }
            if (count > 0) {
                copy.merge(piece, count, Integer::sum);
            }
        });
        return copy.isEmpty() ? EMPTY : new Inventory(Collections.unmodifiableMap(copy));
    }

    /**
     * Starts building an inventory piece by piece.
     *
     * @return a new, empty builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns how many of a piece this inventory holds.
     *
     * @param piece the piece to look up
     * @return the quantity held, or 0 if the piece is absent
     */
    public int count(Piece piece) {
        return counts.getOrDefault(piece, 0);
    }

    /**
     * Returns the contents as a map, sorted by design id then colour so output is stable.
     *
     * @return an unmodifiable, sorted view of the positive counts
     */
    public Map<Piece, Integer> asMap() {
        return Collections.unmodifiableMap(new TreeMap<>(counts));
    }

    /**
     * Tells whether this inventory holds no pieces at all.
     *
     * @return {@code true} if there are no pieces
     */
    public boolean isEmpty() {
        return counts.isEmpty();
    }

    /**
     * Returns the total number of pieces, counting every unit.
     *
     * @return the sum of all quantities
     */
    public int totalCount() {
        return counts.values().stream().mapToInt(Integer::intValue).sum();
    }

    /**
     * Tells whether this inventory holds at least the required quantity of every required piece.
     *
     * @param required the pieces needed, e.g. a set's requirements
     * @return {@code true} if nothing in {@code required} is missing from this inventory
     */
    public boolean covers(Inventory required) {
        return required.counts.entrySet().stream()
                .allMatch(e -> count(e.getKey()) >= e.getValue());
    }

    /**
     * Returns the pieces still needed to satisfy {@code required}. Only shortfalls are included:
     * pieces held in sufficient quantity, and surplus pieces, do not appear.
     *
     * @param required the pieces needed, e.g. a set's requirements
     * @return the shortfall per piece; empty exactly when {@link #covers(Inventory)} is {@code true}
     */
    public Inventory missing(Inventory required) {
        Map<Piece, Integer> deficit = new HashMap<>();
        required.counts.forEach((piece, needed) -> {
            int shortBy = needed - count(piece);
            if (shortBy > 0) {
                deficit.put(piece, shortBy);
            }
        });
        return of(deficit);
    }

    /**
     * Pools two inventories, as when users combine their collections.
     *
     * @param other the inventory to add
     * @return a new inventory whose count for each piece is the sum of both
     */
    public Inventory plus(Inventory other) {
        Map<Piece, Integer> sum = new HashMap<>(counts);
        other.counts.forEach((piece, count) -> sum.merge(piece, count, Integer::sum));
        return of(sum);
    }

    /**
     * Returns the pieces both inventories hold. The result is covered by both operands.
     *
     * @param other the inventory to intersect with
     * @return a new inventory whose count for each piece is the smaller of the two counts
     */
    public Inventory min(Inventory other) {
        Map<Piece, Integer> common = new HashMap<>();
        counts.forEach((piece, count) -> {
            int both = Math.min(count, other.count(piece));
            if (both > 0) {
                common.put(piece, both);
            }
        });
        return of(common);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Inventory other && counts.equals(other.counts);
    }

    @Override
    public int hashCode() {
        return counts.hashCode();
    }

    @Override
    public String toString() {
        return "Inventory" + asMap();
    }

    /** Mutable builder for {@link Inventory}; repeated pieces are summed. */
    public static final class Builder {
        private final Map<Piece, Integer> counts = new HashMap<>();

        private Builder() {
        }

        /**
         * Adds a quantity of a piece given by design id and colour.
         *
         * @param designId   the piece's design id, e.g. "3023"
         * @param colourCode the piece's colour (material) code
         * @param count      quantity to add; may be 0
         * @return this builder
         * @throws IllegalArgumentException if {@code count} is negative or {@code designId} is blank
         * @throws NullPointerException     if {@code designId} is null
         */
        public Builder add(String designId, int colourCode, int count) {
            return add(new Piece(designId, colourCode), count);
        }

        /**
         * Adds a quantity of a piece.
         *
         * @param piece the piece to add
         * @param count quantity to add; may be 0
         * @return this builder
         * @throws IllegalArgumentException if {@code count} is negative
         */
        public Builder add(Piece piece, int count) {
            if (count < 0) {
                throw new IllegalArgumentException("Negative count for " + piece + ": " + count);
            }
            counts.merge(piece, count, Integer::sum);
            return this;
        }

        /**
         * Builds the inventory from everything added so far.
         *
         * @return an immutable inventory
         */
        public Inventory build() {
            return Inventory.of(counts);
        }
    }
}
