package org.work.buildercatalogue.domain.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Validation and immutability of the small domain records. */
class DomainRecordsTest {

    private static final Inventory SOME_PIECES = Inventory.builder().add("3023", 7, 2).build();

    @Test
    void userRequiresAllFields() {
        assertThatThrownBy(() -> new User(null, "brickfan35", SOME_PIECES)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new User("id", null, SOME_PIECES)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new User("id", "brickfan35", null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void brickSetRequiresIdNameAndRequirements() {
        assertThatThrownBy(() -> new BrickSet(null, "car-wash", "242XX", SOME_PIECES))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BrickSet("id", null, "242XX", SOME_PIECES))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BrickSet("id", "car-wash", "242XX", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void brickSetNumberIsOptional() {
        assertThat(new BrickSet("id", "car-wash", null, SOME_PIECES).setNumber()).isNull();
    }

    @Test
    void collaborationResultCanBuildAloneOnlyWhenNothingIsMissing() {
        assertThat(new CollaborationResult(Inventory.empty(), List.of()).canBuildAlone()).isTrue();
        assertThat(new CollaborationResult(SOME_PIECES, List.of()).canBuildAlone()).isFalse();
    }

    @Test
    void collaborationResultCopiesGroupsDefensively() {
        List<String> group = new ArrayList<>(List.of("alice"));
        List<List<String>> groups = new ArrayList<>(List.of(group));
        CollaborationResult result = new CollaborationResult(SOME_PIECES, groups);

        group.add("mallory");
        groups.add(List.of("eve"));

        assertThat(result.collaboratorGroups()).containsExactly(List.of("alice"));
        assertThatThrownBy(() -> result.collaboratorGroups().getFirst().add("x"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void customBuildResultCopiesUsersDefensively() {
        List<String> users = new ArrayList<>(List.of("alice"));
        CustomBuildResult result = new CustomBuildResult(SOME_PIECES, users, 10);

        users.add("mallory");

        assertThat(result.usersAbleToBuild()).containsExactly("alice");
        assertThat(result.otherUserCount()).isEqualTo(10);
    }
}
