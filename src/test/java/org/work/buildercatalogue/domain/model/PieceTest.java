package org.work.buildercatalogue.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PieceTest {

    @Test
    void sameDesignAndColourAreEqual() {
        assertThat(new Piece("3023", 7)).isEqualTo(new Piece("3023", 7))
                .hasSameHashCodeAs(new Piece("3023", 7));
    }

    @Test
    void sameDesignInDifferentColoursAreDifferentPieces() {
        assertThat(new Piece("3023", 7)).isNotEqualTo(new Piece("3023", 5));
    }

    @Test
    void rejectsNullDesignId() {
        assertThatThrownBy(() -> new Piece(null, 7))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("designId");
    }

    @Test
    void rejectsBlankDesignId() {
        assertThatThrownBy(() -> new Piece("  ", 7))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("designId");
    }

    @Test
    void ordersByDesignIdThenColour() {
        assertThat(new Piece("3023", 7)).isLessThan(new Piece("4286", 1));
        assertThat(new Piece("3023", 1)).isLessThan(new Piece("3023", 7));
        assertThat(new Piece("3023", 7).compareTo(new Piece("3023", 7))).isZero();
    }
}
