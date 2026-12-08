package org.work.buildercatalogue.domain.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.ColourSubstitution;
import org.work.buildercatalogue.domain.model.Inventory;
import org.work.buildercatalogue.domain.model.Piece;
import org.work.buildercatalogue.domain.model.User;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class ColourSubstitutionFinderTest {

    // Real colour codes from the catalogue API's /api/colours.
    private static final int WHITE = 1;
    private static final int TAN = 2;
    private static final int RED = 5;
    private static final int GREEN = 6;
    private static final int BLUE = 7;
    private static final int ORANGE = 4;

    private final ColourSubstitutionFinder finder = new ColourSubstitutionFinder();

    // ---- findScheme: the examples from the README and the rules of the plan ----

    @Test
    void findsTheSchemeOfTheReadmeExampleWhiteWallsRedRoofGreenFlag() {
        // Set: 2 walls (3001) white, 2 roof tiles (3002) red, 1 flag (3003) green.
        // Hand trace: walls need 2 in a colour, only red has 2 -> {RED}; roof needs 2, only blue has 2 -> {BLUE};
        // flag needs 1, only green has it -> {GREEN}. Every list has one entry, so the scheme is unique.
        BrickSet house = set("house", Inventory.builder()
                .add("3001", WHITE, 2).add("3002", RED, 2).add("3003", GREEN, 1).build());
        User user = user(Inventory.builder()
                .add("3001", RED, 2).add("3002", BLUE, 2).add("3003", GREEN, 1).build());

        ColourSubstitution result = finder.findScheme(user, house).orElseThrow();

        assertThat(result.set()).isSameAs(house);
        assertThat(result.scheme()).containsExactly(
                Map.entry(WHITE, RED), Map.entry(RED, BLUE), Map.entry(GREEN, GREEN));
        assertThat(result.changes()).containsExactly(Map.entry(WHITE, RED), Map.entry(RED, BLUE));
    }

    @Test
    void anUnchangedColourMapsToItselfAndIsAbsentFromChanges() {
        // Hand trace: colour 1 (A) -> user owns A only in 1 -> {1}; colour 5 (B) -> B only in 7 -> {7}.
        BrickSet set = set("kept", Inventory.builder().add("A", WHITE, 1).add("B", RED, 1).build());
        User user = user(Inventory.builder().add("A", WHITE, 1).add("B", BLUE, 1).build());

        ColourSubstitution result = finder.findScheme(user, set).orElseThrow();

        assertThat(result.scheme()).containsExactly(Map.entry(WHITE, WHITE), Map.entry(RED, BLUE));
        assertThat(result.changes()).containsExactly(Map.entry(RED, BLUE));
    }

    @Test
    void allowsTwoColoursToSwapPlaces() {
        // Hand trace: colour 1 needs A, user has A only in 2 -> {2}; colour 2 needs B, user has B only in 1 -> {1}.
        BrickSet set = set("swap", Inventory.builder().add("A", WHITE, 1).add("B", TAN, 1).build());
        User user = user(Inventory.builder().add("A", TAN, 1).add("B", WHITE, 1).build());

        ColourSubstitution result = finder.findScheme(user, set).orElseThrow();

        assertThat(result.scheme()).containsExactly(Map.entry(WHITE, TAN), Map.entry(TAN, WHITE));
        assertThat(result.changes()).isEqualTo(result.scheme());
    }

    @Test
    void forbidsMergingTwoSetColoursIntoOneColour() {
        // Both set colours can only be built in blue; the user's other colour (tan) fits neither.
        BrickSet set = set("merge", Inventory.builder().add("A", WHITE, 1).add("B", RED, 1).build());
        User user = user(Inventory.builder()
                .add("A", BLUE, 1).add("B", BLUE, 1).add("C", TAN, 1).build());

        assertThat(finder.findScheme(user, set)).isEmpty();
    }

    @Test
    void forbidsSplittingAColourGroupAcrossTwoColours() {
        // White group needs designs A and B. A is enough only in tan, B only in red; no single colour has both.
        BrickSet set = set("split", Inventory.builder().add("A", WHITE, 1).add("B", WHITE, 1).build());
        User user = user(Inventory.builder().add("A", TAN, 1).add("B", RED, 1).build());

        assertThat(finder.findScheme(user, set)).isEmpty();
    }

    @Test
    void aColourGroupWithSeveralDesignsMovesTogetherWhenOneColourHasThemAll() {
        // White group: 2 of A and 1 of B. Red holds exactly that, blue holds only A: red is the single candidate.
        BrickSet set = set("group", Inventory.builder().add("A", WHITE, 2).add("B", WHITE, 1).build());
        User user = user(Inventory.builder()
                .add("A", RED, 2).add("B", RED, 1).add("A", BLUE, 5).build());

        ColourSubstitution result = finder.findScheme(user, set).orElseThrow();

        assertThat(result.scheme()).containsExactly(Map.entry(WHITE, RED));
    }

    @ParameterizedTest(name = "owning {0} of 3 required is buildable: {1}")
    @CsvSource({
            "2, false",
            "3, true",
            "4, true",
            "400, true"
    })
    void aReplacementColourNeedsAtLeastTheRequiredQuantityAndSurplusDoesNotMatter(int owned, boolean buildable) {
        BrickSet set = set("quantity", Inventory.builder().add("A", WHITE, 3).build());
        // Colour 1 holds 2 so it is too short as well; only the red stock varies.
        User user = user(Inventory.builder().add("A", WHITE, 2).add("A", RED, owned).build());

        Optional<ColourSubstitution> result = finder.findScheme(user, set);

        assertThat(result.isPresent()).isEqualTo(buildable);
        result.ifPresent(r -> assertThat(r.scheme()).containsExactly(Map.entry(WHITE, RED)));
    }

    @Test
    void shortByOneInEveryCandidateColourGivesNoScheme() {
        BrickSet set = set("short", Inventory.builder().add("A", WHITE, 3).add("B", WHITE, 1).build());
        User user = user(Inventory.builder()
                .add("A", RED, 2).add("B", RED, 1)
                .add("A", BLUE, 3).add("B", BLUE, 0)
                .add("A", GREEN, 3).build());

        assertThat(finder.findScheme(user, set)).isEmpty();
    }

    @Test
    void aSetColourWithNoCandidateGivesNoScheme() {
        // The user owns two colours (so there is room), but nobody has design B anywhere.
        BrickSet set = set("nocandidate", Inventory.builder().add("A", WHITE, 1).add("B", RED, 1).build());
        User user = user(Inventory.builder().add("A", WHITE, 1).add("C", BLUE, 1).build());

        assertThat(finder.findScheme(user, set)).isEmpty();
    }

    @Test
    void aSetUsingMoreColoursThanTheUserOwnsGivesNoScheme() {
        // Three set colours, but the user's pieces exist in only two colours, each of which fits every group.
        BrickSet set = set("toomany", Inventory.builder()
                .add("A", WHITE, 1).add("B", TAN, 1).add("C", ORANGE, 1).build());
        User user = user(Inventory.builder()
                .add("A", RED, 1).add("B", RED, 1).add("C", RED, 1)
                .add("A", BLUE, 1).add("B", BLUE, 1).add("C", BLUE, 1).build());

        assertThat(finder.findScheme(user, set)).isEmpty();
    }

    @Test
    void anEmptyInventoryCannotBuildANonEmptySet() {
        BrickSet set = set("any", Inventory.builder().add("A", WHITE, 1).build());

        assertThat(finder.findScheme(user(Inventory.empty()), set)).isEmpty();
    }

    @Test
    void findsASchemeThatNeedsAnEarlierColourToStepAside() {
        // Hand trace: colour 1 (A) candidates: A is owned in 1 and 7 -> [1, 7] (itself first).
        // Colour 2 (B): B owned only in 1 -> [1]. A greedy pick gives 1 -> 1 and strands colour 2;
        // the augmenting path moves colour 1 to 7. Colour 2 is forced onto 1, so the scheme is unique.
        BrickSet set = set("augment", Inventory.builder().add("A", WHITE, 1).add("B", TAN, 1).build());
        User user = user(Inventory.builder()
                .add("A", WHITE, 1).add("A", BLUE, 1).add("B", WHITE, 1).build());

        ColourSubstitution result = finder.findScheme(user, set).orElseThrow();

        assertThat(result.scheme()).containsExactly(Map.entry(WHITE, BLUE), Map.entry(TAN, WHITE));
    }

    @Test
    void neverMapsTwoSetColoursToTheSameColourEvenWhenQuantitiesWouldAllowIt() {
        // Red alone could hold both A and B, but only one set colour may use it.
        // Hand trace: colour 1 (A) -> A in 5 and 7 -> [5, 7]; colour 2 (B) -> B in 5 only -> [5].
        // Colour 1 first takes 5, colour 2 forces it to 7: unique scheme {1->7, 2->5}.
        BrickSet set = set("injective", Inventory.builder().add("A", WHITE, 1).add("B", TAN, 1).build());
        User user = user(Inventory.builder()
                .add("A", RED, 1).add("B", RED, 1).add("A", BLUE, 1).build());

        ColourSubstitution result = finder.findScheme(user, set).orElseThrow();

        assertThat(result.scheme()).containsExactly(Map.entry(WHITE, BLUE), Map.entry(TAN, RED));
        assertIsValidScheme(result, user);
    }

    @Test
    void returnsAValidSchemeWhenSeveralSchemesExist() {
        BrickSet set = set("many", Inventory.builder()
                .add("A", WHITE, 2).add("B", TAN, 1).add("C", ORANGE, 3).build());
        User user = user(Inventory.builder()
                .add("A", RED, 2).add("A", BLUE, 9).add("A", GREEN, 2)
                .add("B", RED, 1).add("B", BLUE, 1).add("B", GREEN, 4)
                .add("C", RED, 3).add("C", BLUE, 3).add("C", GREEN, 3).build());

        ColourSubstitution result = finder.findScheme(user, set).orElseThrow();

        assertThat(result.set()).isSameAs(set);
        assertIsValidScheme(result, user);
    }

    // ---- findScheme: sets that are already buildable ----

    @Test
    void anAlreadyBuildableSetGetsTheIdentitySchemeWithNoChanges() {
        BrickSet set = set("asis", Inventory.builder().add("A", WHITE, 2).add("B", RED, 1).build());
        User user = user(Inventory.builder().add("A", WHITE, 2).add("B", RED, 1).add("A", BLUE, 9).build());

        ColourSubstitution result = finder.findScheme(user, set).orElseThrow();

        assertThat(result.scheme()).containsExactly(Map.entry(WHITE, WHITE), Map.entry(RED, RED));
        assertThat(result.changes()).isEmpty();
    }

    @Test
    void theOriginalColourIsTriedBeforeOtherColoursSoAnAlreadyBuildableSetIsNotShuffled() {
        // Hand trace: the user owns A and B in both white and tan. Colour 1: [1, 2] (itself first, then 2).
        // Colour 2: [2, 1] (itself first). Colour 1 takes 1, colour 2 takes 2: identity.
        // Ascending order without "itself first" would give colour 2 -> 1 and force the swap {1->2, 2->1}.
        BrickSet set = set("prefer", Inventory.builder().add("A", WHITE, 1).add("B", TAN, 1).build());
        User user = user(Inventory.builder()
                .add("A", WHITE, 1).add("A", TAN, 1).add("B", WHITE, 1).add("B", TAN, 1).build());

        ColourSubstitution result = finder.findScheme(user, set).orElseThrow();

        assertThat(result.changes()).isEmpty();
        assertThat(result.scheme()).containsExactly(Map.entry(WHITE, WHITE), Map.entry(TAN, TAN));
    }

    @Test
    void aSetWithNoRequirementsGetsAnEmptyScheme() {
        ColourSubstitution result = finder.findScheme(user(Inventory.empty()), set("nothing", Inventory.empty()))
                .orElseThrow();

        assertThat(result.scheme()).isEmpty();
        assertThat(result.changes()).isEmpty();
    }

    // ---- findSubstitutableSets ----

    @Test
    void listsOnlyTheSetsBuildableThroughASubstitutionSortedByName() {
        List<ColourSubstitution> result = finder.findSubstitutableSets(mixedUser(), mixedSets());

        assertThat(result).extracting(s -> s.set().name()).containsExactly("beta", "zeta");
    }

    @Test
    void excludesSetsThatAreAlreadyBuildableAsTheyAre() {
        List<ColourSubstitution> result = finder.findSubstitutableSets(mixedUser(), mixedSets());

        assertThat(result).extracting(s -> s.set().name()).doesNotContain("alpha");
    }

    @Test
    void excludesSetsWithNoValidScheme() {
        List<ColourSubstitution> result = finder.findSubstitutableSets(mixedUser(), mixedSets());

        assertThat(result).extracting(s -> s.set().name()).doesNotContain("gamma");
    }

    @Test
    void carriesTheSchemeOfEachSubstitutableSet() {
        List<ColourSubstitution> result = finder.findSubstitutableSets(mixedUser(), mixedSets());

        assertThat(result.get(0).scheme()).containsExactly(Map.entry(WHITE, RED));
        assertThat(result.get(1).scheme()).containsExactly(Map.entry(WHITE, BLUE));
        assertThat(result.get(1).changes()).isEqualTo(Map.of(WHITE, BLUE));
    }

    @Test
    void anEmptySetListGivesAnEmptyList() {
        assertThat(finder.findSubstitutableSets(mixedUser(), List.of())).isEmpty();
    }

    @Test
    void noSubstitutableSetsGivesAnEmptyList() {
        List<BrickSet> sets = List.of(
                set("alpha", Inventory.builder().add("A", WHITE, 1).build()),
                set("gamma", Inventory.builder().add("D", WHITE, 1).build()));

        assertThat(finder.findSubstitutableSets(mixedUser(), sets)).isEmpty();
    }

    @Test
    void anEmptyInventoryHasNoSubstitutableSets() {
        assertThat(finder.findSubstitutableSets(user(Inventory.empty()), mixedSets())).isEmpty();
    }

    // ---- fixtures ----

    /** Owns A in white (alpha, as is), B in red (beta needs it in white), C in blue (zeta needs it in white). */
    private static User mixedUser() {
        return user(Inventory.builder().add("A", WHITE, 1).add("B", RED, 1).add("C", BLUE, 1).build());
    }

    /** Deliberately not in name order. */
    private static List<BrickSet> mixedSets() {
        return List.of(
                set("zeta", Inventory.builder().add("C", WHITE, 1).build()),
                set("alpha", Inventory.builder().add("A", WHITE, 1).build()),
                set("gamma", Inventory.builder().add("D", WHITE, 1).build()),
                set("beta", Inventory.builder().add("B", WHITE, 1).build()));
    }

    private static BrickSet set(String name, Inventory requirements) {
        return new BrickSet("id-" + name, name, "N-" + name, requirements);
    }

    private static User user(Inventory inventory) {
        return new User("id", "dr_crocodile", inventory);
    }

    /**
     * Checks every plan rule on a scheme: it covers every colour of the set, no two colours share a target,
     * and the user owns enough of every (design, target colour) pair the set needs.
     */
    private static void assertIsValidScheme(ColourSubstitution substitution, User user) {
        Map<Integer, Integer> scheme = substitution.scheme();
        Set<Integer> setColours = new HashSet<>();
        for (Map.Entry<Piece, Integer> required : substitution.set().requirements().asMap().entrySet()) {
            Piece piece = required.getKey();
            setColours.add(piece.colourCode());
            assertThat(scheme).as("set colour %d is mapped", piece.colourCode()).containsKey(piece.colourCode());
            Piece wanted = new Piece(piece.designId(), scheme.get(piece.colourCode()));
            assertThat(user.inventory().count(wanted))
                    .as("user owns enough of %s", wanted)
                    .isGreaterThanOrEqualTo(required.getValue());
        }
        assertThat(scheme.keySet()).as("scheme covers exactly the set colours").isEqualTo(setColours);
        assertThat(Set.copyOf(scheme.values())).as("no two colours share a target").hasSameSizeAs(scheme.values());
    }
}
