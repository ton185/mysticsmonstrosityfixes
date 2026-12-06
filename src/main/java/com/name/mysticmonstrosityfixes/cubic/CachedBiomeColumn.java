package com.name.mysticmonstrosityfixes.cubic;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-thread cache of the biome holders sampled down one chunk's centre column. Every structure in
 * a chunk checks the same column while looking for its vertical layer, so the climate lookup is
 * shared instead of repeated once per structure per step.
 */
public final class CachedBiomeColumn {
    private final BiomeSource source;
    private final RandomState random;
    private final long chunkPos;
    private final Map<Integer, Holder<Biome>> biomes = new HashMap<>();

    public CachedBiomeColumn(BiomeSource source, RandomState random, long chunkPos) {
        this.source = source;
        this.random = random;
        this.chunkPos = chunkPos;
    }

    public boolean matches(BiomeSource source, RandomState random, long chunkPos) {
        return this.source == source && this.random == random && this.chunkPos == chunkPos;
    }

    public Holder<Biome> get(int blockY) {
        return this.biomes.get(blockY);
    }

    public void put(int blockY, Holder<Biome> biome) {
        this.biomes.put(blockY, biome);
    }
}
