package org.work.buildercatalogue.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ColourSubstitutionTest {

    private static final BrickSet SET = new BrickSet("id", "coffee-bar", "10-XX",
            Inventory.builder().add("3001", 1, 2).build());

    @Test
    void requiresASet() {
        assertThatThrownBy(() -> new ColourSubstitution(null, Map.of(1, 1)))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void requiresAScheme() {
        assertThatThrownBy(() -> new ColourSubstitution(SET, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void exposesTheSetItWasCreatedWith() {
        assertThat(new ColourSubstitution(SET, Map.of(1, 5)).set()).isSameAs(SET);
    }

    @Test
    void copiesTheSchemeDefensively() {
        Map<Integer, Integer> scheme = new HashMap<>(Map.of(1, 5));
        ColourSubstitution substitution = new ColourSubstitution(SET, scheme);

        scheme.put(2, 7);
        scheme.put(1, 9);

        assertThat(substitution.scheme()).isEqualTo(Map.of(1, 5));
    }

    @Test
    void keepsTheSchemeSortedByColour() {
        Map<Integer, Integer> unordered = new HashMap<>();
        unordered.put(7, 1);
        unordered.put(1, 5);
        unordered.put(5, 5);
        unordered.put(152, 2);

        ColourSubstitution substitution = new ColourSubstitution(SET, unordered);

        assertThat(substitution.scheme().keySet()).containsExactly(1, 5, 7, 152);
    }

    @Test
    void theSchemeCannotBeModified() {
        ColourSubstitution substitution = new ColourSubstitution(SET, Map.of(1, 5));

        assertThatThrownBy(() -> substitution.scheme().put(2, 7))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> substitution.scheme().remove(1))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void changesListsOnlyTheColoursThatChangeSortedByFromColour() {
        Map<Integer, Integer> scheme = new HashMap<>();
        scheme.put(7, 1);   // changes
        scheme.put(5, 5);   // kept
        scheme.put(1, 5);   // changes
        scheme.put(6, 6);   // kept

        Map<Integer, Integer> changes = new ColourSubstitution(SET, scheme).changes();

        assertThat(changes).containsExactly(Map.entry(1, 5), Map.entry(7, 1));
    }

    @Test
    void changesDoesNotAlterTheFullScheme() {
        ColourSubstitution substitution = new ColourSubstitution(SET, Map.of(1, 5, 6, 6));

        substitution.changes();

        assertThat(substitution.scheme()).containsExactly(Map.entry(1, 5), Map.entry(6, 6));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("schemesAndTheirChanges")
    void changesContainsExactlyTheNonIdentityEntries(String name, Map<Integer, Integer> scheme,
                                                     Map<Integer, Integer> expectedChanges) {
        ColourSubstitution substitution = new ColourSubstitution(SET, scheme);

        assertThat(substitution.changes()).isEqualTo(expectedChanges);
    }

    static Stream<Object[]> schemesAndTheirChanges() {
        return Stream.of(
                new Object[]{"empty scheme", Map.of(), Map.of()},
                new Object[]{"identity scheme", Map.of(1, 1, 5, 5), Map.of()},
                new Object[]{"every colour changes", Map.of(1, 5, 5, 7), Map.of(1, 5, 5, 7)},
                new Object[]{"swap", Map.of(1, 2, 2, 1), Map.of(1, 2, 2, 1)},
                new Object[]{"mixed", Map.of(1, 5, 5, 7, 6, 6), Map.of(1, 5, 5, 7)}
        );
    }
}
