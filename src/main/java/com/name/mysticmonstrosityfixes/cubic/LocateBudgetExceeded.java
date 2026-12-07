package com.name.mysticmonstrosityfixes.cubic;

/**
 * Thrown inside a bounded {@code /locate biome} search when its time budget is exhausted. Kept
 * outside the mixin package so the mixin may instantiate it directly.
 */
public final class LocateBudgetExceeded extends RuntimeException {
    public LocateBudgetExceeded() {
        super(null, null, false, false);
    }
}
