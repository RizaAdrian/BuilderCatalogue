package org.work.buildercatalogue.domain.service;

import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.ColourSubstitution;
import org.work.buildercatalogue.domain.model.Piece;
import org.work.buildercatalogue.domain.model.User;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Finds the sets a user can build by substituting colours.
 *
 * <p>A colour scheme maps each colour of a set to the colour it is built in. A scheme is valid when
 * it is:
 * <ul>
 *   <li><b>consistent</b>: every piece of one set colour gets the same new colour, so a colour group
 *       is never split;</li>
 *   <li><b>injective</b>: two set colours never share a new colour, so nothing merges;</li>
 *   <li><b>stocked</b>: the user owns at least the required quantity of every (design, new colour)
 *       pair.</li>
 * </ul>
 * Keeping a colour is allowed, and so is moving onto a colour the set already uses as long as that
 * colour moves too (a swap). Each set is judged on its own. Only one scheme is returned per set:
 * it is deterministic and prefers keeping colours, but it is not guaranteed to have the fewest
 * changes.
 *
 * <p>Per set with {@code k} colours, {@code m} user colours and {@code p} distinct pieces, the
 * candidate colours cost O(m·p) inventory lookups and the matching costs O(k·E) with E ≤ k·m
 * (see {@link BipartiteMatcher}). This stays polynomial, unlike trying every colour permutation.
 */
public class ColourSubstitutionFinder {

    /** Creates a finder. It holds no state, so one instance can be shared. */
    public ColourSubstitutionFinder() {
    }

    /**
     * Finds one valid colour scheme for a set.
     *
     * @param user the user whose inventory is used
     * @param set  the set to build
     * @return a scheme covering every colour of the set (the identity scheme if the set is already
     *         buildable), or empty if no valid scheme exists
     */
    public Optional<ColourSubstitution> findScheme(User user, BrickSet set) {
        Map<Integer, Map<String, Integer>> groups = groupByColour(set);
        List<Integer> userColours = new ArrayList<>(userColours(user));
        List<Integer> setColours = new ArrayList<>(groups.keySet());

        List<List<Integer>> candidates = new ArrayList<>();
        for (int setColour : setColours) {
            candidates.add(candidatesFor(setColour, groups.get(setColour), userColours, user));
        }

        return BipartiteMatcher.matchAll(candidates, userColours.size()).map(matched -> {
            Map<Integer, Integer> scheme = new TreeMap<>();
            for (int i = 0; i < setColours.size(); i++) {
                scheme.put(setColours.get(i), userColours.get(matched[i]));
            }
            return new ColourSubstitution(set, scheme);
        });
    }

    /**
     * Finds the sets that become buildable only through a colour substitution.
     *
     * @param user the user whose inventory is used
     * @param sets the sets to consider
     * @return one substitution per set the user cannot build as it is but can build with some
     *         scheme, sorted by set name
     */
    public List<ColourSubstitution> findSubstitutableSets(User user, List<BrickSet> sets) {
        return sets.stream()
                .filter(set -> !user.inventory().covers(set.requirements()))
                .map(set -> findScheme(user, set))
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing(substitution -> substitution.set().name()))
                .toList();
    }

    /**
     * Groups a set's requirements by colour.
     *
     * @param set the set to group
     * @return set colour to (design to quantity), colours ascending
     */
    private static Map<Integer, Map<String, Integer>> groupByColour(BrickSet set) {
        Map<Integer, Map<String, Integer>> groups = new TreeMap<>();
        set.requirements().asMap().forEach((piece, quantity) ->
                groups.computeIfAbsent(piece.colourCode(), colour -> new TreeMap<>())
                        .put(piece.designId(), quantity));
        return groups;
    }

    /**
     * Lists the distinct colours present in the user's inventory.
     *
     * @param user the user whose inventory is read
     * @return the colour codes, ascending
     */
    private static TreeSet<Integer> userColours(User user) {
        TreeSet<Integer> colours = new TreeSet<>();
        for (Piece piece : user.inventory().asMap().keySet()) {
            colours.add(piece.colourCode());
        }
        return colours;
    }

    /**
     * Lists the user colours that can supply a whole colour group, as matcher vertex indices. The
     * group's own colour comes first so an already-fitting colour is kept.
     *
     * @param setColour   the colour of the group
     * @param group       design to required quantity for that colour
     * @param userColours the user's colours, ascending; the index is the matcher vertex
     * @param user        the user whose stock is checked
     * @return indices into {@code userColours}, own colour first, then ascending
     */
    private static List<Integer> candidatesFor(int setColour, Map<String, Integer> group,
                                               List<Integer> userColours, User user) {
        List<Integer> candidates = new ArrayList<>();
        for (int index = 0; index < userColours.size(); index++) {
            int colour = userColours.get(index);
            if (canSupply(colour, group, user)) {
                if (colour == setColour) {
                    candidates.add(0, index);
                } else {
                    candidates.add(index);
                }
            }
        }
        return candidates;
    }

    /**
     * Tells whether the user owns enough of every design of a group in one colour.
     *
     * @param colour the colour to check
     * @param group  design to required quantity
     * @param user   the user whose stock is checked
     * @return {@code true} if every design is held in at least the required quantity
     */
    private static boolean canSupply(int colour, Map<String, Integer> group, User user) {
        return group.entrySet().stream().allMatch(required ->
                user.inventory().count(new Piece(required.getKey(), colour)) >= required.getValue());
    }
}
