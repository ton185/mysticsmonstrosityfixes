package com.name.mysticmonstrosityfixes.cubic;

/**
 * Vertical anchor shared between the nearest-structure search hook and the structure-generation
 * height window hook. Kept in a normal class so the two mixins do not reference each other's
 * transformed class.
 */
public final class CubicStructureSearchAnchor {
    private static final ThreadLocal<Integer> NEAREST_Y = new ThreadLocal<>();

    private CubicStructureSearchAnchor() {
    }

    public static void setNearestY(int y) {
        NEAREST_Y.set(y);
    }

    public static Integer nearestY() {
        return NEAREST_Y.get();
    }

    public static void clear() {
        NEAREST_Y.remove();
    }
}
