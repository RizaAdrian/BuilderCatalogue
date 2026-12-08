package org.work.buildercatalogue.domain.model;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * A set together with the colour scheme that makes it buildable: for every colour the set uses,
 * the colour the user builds it in. A colour mapped to itself is kept.
 *
 * @param set    the set to build
 * @param scheme set colour to colour used, covering every colour of the set; copied, sorted by
 *               set colour and unmodifiable
 */
public record ColourSubstitution(BrickSet set, Map<Integer, Integer> scheme) {

    /**
     * Validates the fields and takes a sorted, unmodifiable copy of the scheme.
     *
     * @throws NullPointerException if {@code set} or {@code scheme} is null
     */
    public ColourSubstitution {
        Objects.requireNonNull(set, "set");
        Objects.requireNonNull(scheme, "scheme");
        scheme = Collections.unmodifiableMap(new TreeMap<>(scheme));
    }

    /**
     * Returns only the colours that actually change.
     *
     * @return set colour to replacement colour for every entry whose two colours differ, sorted by
     *         set colour and unmodifiable
     */
    public Map<Integer, Integer> changes() {
        Map<Integer, Integer> changed = new TreeMap<>();
        scheme.forEach((from, to) -> {
            if (!from.equals(to)) {
                changed.put(from, to);
            }
        });
        return Collections.unmodifiableMap(changed);
    }
}
