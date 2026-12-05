package com.mite.world.map;

import java.util.Arrays;

/** yh:74,129,135-143: canonical block IDs, not modern registry order, own the histogram. */
public final class MiteMapHistogram {
    private MiteMapHistogram() {}

    /** Returns the modern representative for the winning canonical bin. */
    public static int winner(int[] counts, int[] canonicalIds, int[] totals, int[] representatives) {
        Arrays.fill(totals, 0);
        Arrays.fill(representatives, -1);
        for (int modern = 0; modern < counts.length; modern++) {
            if (counts[modern] <= 0) continue;
            int canonical = canonicalIds[modern];
            int bin = canonical >= 0 && canonical < 256 ? canonical : 256 + modern;
            totals[bin] += counts[modern];
            // Keep the modern carrier with the lowest modern ID for this canonical bin;
            // the canonical bin itself remains the tie-break key below.
            if (representatives[bin] < 0 || modern < representatives[bin]) {
                representatives[bin] = modern;
            }
        }
        int bestCount = 0;
        int bestCanonical = Integer.MAX_VALUE;
        int bestModern = 0;
        for (int bin = 0; bin < totals.length; bin++) {
            if (totals[bin] > bestCount || (totals[bin] == bestCount && totals[bin] > 0
                    && bin < bestCanonical)) {
                bestCount = totals[bin];
                bestCanonical = bin;
                bestModern = representatives[bin];
            }
        }
        return bestModern;
    }
}
