package org.work.buildercatalogue.domain.service;

import org.junit.jupiter.api.Test;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.ColourSubstitution;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.Piece;
import org.work.buildercatalogue.domain.model.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cross-checks {@link ColourSubstitutionFinder} against an independent brute-force oracle that
 * enumerates every injective colour mapping. It uses neither {@code BipartiteMatcher} nor any
 * helper of the finder. The cases are generated from a fixed seed, so the test is deterministic.
 */
class ColourSubstitutionFinderOracleTest {

    private static final long SEED = 12345L;
    private static final int CASES = 400;
    private static final int COLOUR_POOL = 6;
    private static final String[] DESIGNS = {"A", "B", "C"};

    private final ColourSubstitutionFinder finder = new ColourSubstitutionFinder();

    @Test
    void finderAgreesWithBruteForceOnSeededRandomCases() {
        Random random = new Random(SEED);
        int feasible = 0;
        int infeasible = 0;
        int withChanges = 0;

        for (int caseNumber = 0; caseNumber < CASES; caseNumber++) {
            Case generated = generate(random);
            boolean expected = anyValidMappingExists(generated);

            Optional<ColourSubstitution> actual = finder.findScheme(generated.user(), generated.set());

            assertThat(actual.isPresent())
                    .as("feasibility, %s", generated.describe(actual))
                    .isEqualTo(expected);
            if (actual.isPresent()) {
                Map<Integer, Integer> scheme = actual.get().scheme();
                assertThat(isValid(generated, scheme))
                        .as("scheme validity, %s", generated.describe(actual))
                        .isTrue();
                feasible++;
                if (!actual.get().changes().isEmpty()) {
                    withChanges++;
                }
            } else {
                infeasible++;
            }
        }

        // Guard against a degenerate generator making the test pass vacuously.
        assertThat(feasible).as("feasible cases").isGreaterThan(50);
        assertThat(infeasible).as("infeasible cases").isGreaterThan(50);
        assertThat(withChanges).as("feasible cases with a changed colour").isGreaterThan(20);
    }

    private static Case generate(Random random) {
        int setColourCount = 1 + random.nextInt(4);
        int userColourCount = 1 + random.nextInt(5);
        List<Integer> pool = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));

        Collections.shuffle(pool, random);
        List<Integer> setColours = new ArrayList<>(pool.subList(0, setColourCount));
        Inventory.Builder requirements = Inventory.builder();
        for (int colour : setColours) {
            int designCount = 1 + random.nextInt(2);
            for (int i = 0; i < designCount; i++) {
                requirements.add(DESIGNS[random.nextInt(DESIGNS.length)], colour, 1 + random.nextInt(2));
            }
        }

        Collections.shuffle(pool, random);
        Inventory.Builder stock = Inventory.builder();
        for (int colour : pool.subList(0, userColourCount)) {
            for (String design : DESIGNS) {
                if (random.nextInt(100) < 60) {
                    stock.add(design, colour, 1 + random.nextInt(3));
                }
            }
        }

        return new Case(
                new BrickSet("set-id", "set", "000XX", requirements.build()),
                new User("user-id", "user", stock.build()),
                new ArrayList<>(new TreeSet<>(setColours)));
    }

    private static boolean anyValidMappingExists(Case generated) {
        return search(generated, 0, new LinkedHashMap<>(), new HashSet<>());
    }

    private static boolean search(Case generated, int index, Map<Integer, Integer> mapping, Set<Integer> used) {
        if (index == generated.setColours().size()) {
            return isValid(generated, mapping);
        }
        int setColour = generated.setColours().get(index);
        for (int target = 1; target <= COLOUR_POOL; target++) {
            if (used.add(target)) {
                mapping.put(setColour, target);
                boolean found = search(generated, index + 1, mapping, used);
                mapping.remove(setColour);
                used.remove(target);
                if (found) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A scheme is valid if it covers exactly the set colours, is injective and the stock suffices. */
    private static boolean isValid(Case generated, Map<Integer, Integer> scheme) {
        if (!scheme.keySet().equals(new HashSet<>(generated.setColours()))) {
            return false;
        }
        if (new HashSet<>(scheme.values()).size() != scheme.size()) {
            return false;
        }
        for (Map.Entry<Piece, Integer> required : generated.set().requirements().asMap().entrySet()) {
            Piece needed = new Piece(required.getKey().designId(), scheme.get(required.getKey().colourCode()));
            if (generated.user().inventory().count(needed) < required.getValue()) {
                return false;
            }
        }
        return true;
    }

    private record Case(BrickSet set, User user, List<Integer> setColours) {

        String describe(Optional<ColourSubstitution> actual) {
            return "set requirements=" + set.requirements().asMap()
                    + ", inventory=" + user.inventory().asMap()
                    + ", returned scheme=" + actual.map(ColourSubstitution::scheme).orElse(null);
        }
    }
}
