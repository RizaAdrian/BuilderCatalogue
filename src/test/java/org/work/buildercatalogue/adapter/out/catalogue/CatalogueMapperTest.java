package org.work.buildercatalogue.adapter.out.catalogue;

import org.junit.jupiter.api.Test;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.CollectionEntry;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.Part;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.SetDetail;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.SetPiece;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.UserDetail;
import org.work.buildercatalogue.adapter.out.catalogue.CatalogueApiDtos.Variant;
import org.work.buildercatalogue.domain.exception.InvalidCatalogueDataException;
import org.work.buildercatalogue.domain.model.Inventory;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Edge cases of DTO-to-domain mapping that the real fixtures don't contain. */
class CatalogueMapperTest {

    private static final String USERNAME = "brickfan35";

    @Test
    void colourStringIsTrimmedAndParsed() {
        UserDetail dto = new UserDetail("id", "u", List.of(new CollectionEntry("3023", List.of(new Variant(" 7 ", 2)))));

        assertThat(CatalogueMapper.toUser(dto).inventory()).isEqualTo(Inventory.builder().add("3023", 7, 2).build());
    }

    @Test
    void nonNumericColourIsInvalidCatalogueDataNamingTheUser() {
        UserDetail dto = new UserDetail("u-id", USERNAME,
                List.of(new CollectionEntry("3023", List.of(new Variant("blue", 2)))));

        assertThatThrownBy(() -> CatalogueMapper.toUser(dto))
                .isInstanceOf(InvalidCatalogueDataException.class)
                .hasMessage("Invalid catalogue data for user u-id")
                .cause().hasMessageContaining("'blue'").hasMessageContaining(USERNAME);
    }

    @Test
    void missingColourIsInvalidCatalogueData() {
        UserDetail dto = new UserDetail("u-id", USERNAME,
                List.of(new CollectionEntry("3023", List.of(new Variant(null, 2)))));

        assertThatThrownBy(() -> CatalogueMapper.toUser(dto))
                .isInstanceOf(InvalidCatalogueDataException.class)
                .cause().hasMessageContaining("'null'");
    }

    /** The domain rejects a negative count with IllegalArgumentException; from the catalogue it is bad data. */
    @Test
    void negativeCountInAnInventoryIsInvalidCatalogueData() {
        UserDetail dto = new UserDetail("u-id", USERNAME,
                List.of(new CollectionEntry("3023", List.of(new Variant("7", -1)))));

        assertThatThrownBy(() -> CatalogueMapper.toUser(dto))
                .isInstanceOf(InvalidCatalogueDataException.class)
                .hasMessage("Invalid catalogue data for user u-id")
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void blankPieceIdInAnInventoryIsInvalidCatalogueData() {
        UserDetail dto = new UserDetail("u-id", USERNAME,
                List.of(new CollectionEntry(" ", List.of(new Variant("7", 1)))));

        assertThatThrownBy(() -> CatalogueMapper.toUser(dto)).isInstanceOf(InvalidCatalogueDataException.class);
    }

    @Test
    void missingVariantInAnInventoryIsInvalidCatalogueData() {
        List<Variant> variants = new ArrayList<>();
        variants.add(null);
        UserDetail dto = new UserDetail("u-id", USERNAME, List.of(new CollectionEntry("3023", variants)));

        assertThatThrownBy(() -> CatalogueMapper.toUser(dto))
                .isInstanceOf(InvalidCatalogueDataException.class)
                .hasCauseInstanceOf(NullPointerException.class);
    }

    @Test
    void negativeQuantityInASetIsInvalidCatalogueDataNamingTheSet() {
        SetDetail dto = new SetDetail("s-id", "s", "1XX", List.of(new SetPiece(new Part("3023", 7, "rigid"), -4)));

        assertThatThrownBy(() -> CatalogueMapper.toBrickSet(dto))
                .isInstanceOf(InvalidCatalogueDataException.class)
                .hasMessage("Invalid catalogue data for set s-id")
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void blankDesignIdInASetIsInvalidCatalogueData() {
        SetDetail dto = new SetDetail("s-id", "s", "1XX", List.of(new SetPiece(new Part("", 7, "rigid"), 1)));

        assertThatThrownBy(() -> CatalogueMapper.toBrickSet(dto)).isInstanceOf(InvalidCatalogueDataException.class);
    }

    @Test
    void setPieceWithoutAPartIsInvalidCatalogueData() {
        SetDetail dto = new SetDetail("s-id", "s", "1XX", List.of(new SetPiece(null, 1)));

        assertThatThrownBy(() -> CatalogueMapper.toBrickSet(dto))
                .isInstanceOf(InvalidCatalogueDataException.class)
                .hasCauseInstanceOf(NullPointerException.class);
    }

    @Test
    void missingCollectionsAndVariantsMeanNoPieces() {
        assertThat(CatalogueMapper.toUser(new UserDetail("id", "u", null)).inventory().isEmpty()).isTrue();
        assertThat(CatalogueMapper.toUser(new UserDetail("id", "u", List.of(new CollectionEntry("3023", null))))
                .inventory().isEmpty()).isTrue();
    }

    @Test
    void sameColourListedTwiceIsSummed() {
        UserDetail dto = new UserDetail("id", "u", List.of(
                new CollectionEntry("3023", List.of(new Variant("7", 2))),
                new CollectionEntry("3023", List.of(new Variant("7", 3)))));

        assertThat(CatalogueMapper.toUser(dto).inventory()).isEqualTo(Inventory.builder().add("3023", 7, 5).build());
    }

    @Test
    void setPiecesMapToRequirements() {
        SetDetail dto = new SetDetail("id", "s", "1XX", List.of(
                new SetPiece(new Part("3023", 7, "rigid"), 4),
                new SetPiece(new Part("3023", 7, "rigid"), 1)));

        assertThat(CatalogueMapper.toBrickSet(dto).requirements()).isEqualTo(Inventory.builder().add("3023", 7, 5).build());
    }

    @Test
    void missingSetPiecesMeanNoRequirements() {
        assertThat(CatalogueMapper.toBrickSet(new SetDetail("id", "s", "1XX", null)).requirements().isEmpty()).isTrue();
    }
}
