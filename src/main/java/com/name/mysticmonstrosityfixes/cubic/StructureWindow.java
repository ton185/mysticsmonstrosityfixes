package com.name.mysticmonstrosityfixes.cubic;

import net.minecraft.world.level.LevelHeightAccessor;

/**
 * A small vertical view used by structure height scans. Kept outside the mixin package so mixin
 * classes can reference and instantiate it directly.
 */
public record StructureWindow(int minY, int height) implements LevelHeightAccessor {
    @Override
    public int getMinBuildHeight() {
        return this.minY;
    }

    @Override
    public int getHeight() {
        return this.height;
    }
}
