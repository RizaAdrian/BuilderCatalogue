package org.work.buildercatalogue.domain.service;

import java.util.function.Consumer;

/** Small helper for enumerating k-element index combinations in lexicographic order. */
final class Combinations {

    /** Static helpers only. */
    private Combinations() {
    }

    /**
     * Calls {@code action} with every k-combination of {0..n-1}, in lexicographic order.
     *
     * @param n      the number of items to choose from
     * @param k      the combination size; nothing happens if it is negative or greater than {@code n}
     * @param action receives each combination as ascending indices. The same array is reused
     *               between calls, so copy it to keep it.
     */
    static void forEach(int n, int k, Consumer<int[]> action) {
        if (k < 0 || k > n) {
            return;
        }
        int[] indices = new int[k];
        for (int i = 0; i < k; i++) {
            indices[i] = i;
        }
        while (true) {
            action.accept(indices);
            int i = k - 1;
            while (i >= 0 && indices[i] == n - k + i) {
                i--;
            }
            if (i < 0) {
                return;
            }
            indices[i]++;
            for (int j = i + 1; j < k; j++) {
                indices[j] = indices[j - 1] + 1;
            }
        }
    }

    /**
     * Returns the binomial coefficient C(n, k): how many k-combinations {@link #forEach} would produce.
     *
     * <p>Known limitation: each step multiplies before dividing, so for very large inputs the
     * intermediate product can overflow and the result saturates at {@link Long#MAX_VALUE} even
     * when the true value would fit in a {@code long}. That is safe for the only caller, which
     * just compares the result against a limit far below that range.
     *
     * @param n the number of items to choose from
     * @param k the combination size
     * @return C(n, k), 0 if {@code k} is negative or greater than {@code n}, or
     *         {@link Long#MAX_VALUE} if the computation would overflow
     */
    static long count(int n, int k) {
        if (k < 0 || k > n) {
            return 0;
        }
        k = Math.min(k, n - k);
        long result = 1;
        for (int i = 1; i <= k; i++) {
            long next = result * (n - k + i);
            if (next / (n - k + i) != result) {
                return Long.MAX_VALUE;
            }
            result = next / i;
        }
        return result;
    }
}
