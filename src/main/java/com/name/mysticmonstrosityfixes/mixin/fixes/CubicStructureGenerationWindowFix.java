package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.mojang.logging.LogUtils;
import com.name.mysticmonstrosityfixes.cubic.CachedBiomeColumn;
import com.name.mysticmonstrosityfixes.cubic.CubicStructureSearchAnchor;
import com.name.mysticmonstrosityfixes.cubic.StructureWindow;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Bound the height accessor a structure sees while it looks for a generation point. In a cubic
 * dimension a structure start is generated against a view of the whole generation band, which can
 * be twenty thousand blocks tall. Any structure that asks the chunk generator for a surface height
 * then makes {@code NoiseBasedChunkGenerator.getBaseHeight} build a noise column over that whole
 * band. Moog's Structure Lib does this once per corner of its terrain-height check, so a single
 * structure attempt can occupy a chunk worker for more than a second.
 * <p>
 * During a nearest-structure search the searched position's Y is already a good anchor. Normal
 * world generation has no such anchor, so find one: sample the biome column at the chunk centre
 * and use the first Y whose biome the structure accepts, preferring sea level and expanding
 * outwards in both directions. The surface, cavern and sky layers in the Cubic preset each have
 * their own biomes, so a surface structure anchors to the surface and a sky structure anchors to
 * its sky layer. Set {@code -Dmysticmonstrosityfixes.cubicStructureWindow=0} to disable the
 * normal-worldgen window.
 */
@Mixin(Structure.class)
public class CubicStructureGenerationWindowFix {

    private static final int MYSTIC_NEAREST_DEPTH = 256;
    private static final int MYSTIC_NEAREST_ABOVE = 512;
    private static final int MYSTIC_SURFACE_DEPTH = 128;
    private static final int MYSTIC_SURFACE_ABOVE = 256;
    private static final int MYSTIC_SKY_DEPTH = 128;
    private static final int MYSTIC_SKY_ABOVE = 512;
    private static final int MYSTIC_DEEP_DEPTH = 384;
    private static final int MYSTIC_DEEP_ABOVE = 256;
    private static final int MYSTIC_BIOME_SEARCH_STEP = 128;
    private static final int MYSTIC_MIN_CUBIC_HEIGHT = 2048;
    private static final int MYSTIC_SURFACE_TOP = 320;
    private static final boolean MYSTIC_BOUND_NORMAL_GENERATION =
            !"0".equals(System.getProperty("mysticmonstrosityfixes.cubicStructureWindow"));
    private static final int MYSTIC_BIOME_SEARCH_FAILED = Integer.MIN_VALUE;
    private static final Logger MYSTIC_LOGGER = LogUtils.getLogger();
    private static final boolean MYSTIC_LOG_SLOW =
            Boolean.getBoolean("mysticmonstrosityfixes.logSlowStructurePoints");
    private static final ThreadLocal<Long> MYSTIC_START = new ThreadLocal<>();
    private static final ThreadLocal<CachedBiomeColumn> MYSTIC_BIOME_COLUMN = new ThreadLocal<>();

    @Inject(method = "findValidGenerationPoint", at = @At("HEAD"))
    private void mysticmonstrosityfixes$startTimer(
            Structure.GenerationContext context,
            CallbackInfoReturnable<Optional<Structure.GenerationStub>> callback
    ) {
        if (MYSTIC_LOG_SLOW) {
            MYSTIC_START.set(System.nanoTime());
        }
    }

    @Inject(method = "findValidGenerationPoint", at = @At("RETURN"))
    private void mysticmonstrosityfixes$logSlowPoint(
            Structure.GenerationContext context,
            CallbackInfoReturnable<Optional<Structure.GenerationStub>> callback
    ) {
        if (!MYSTIC_LOG_SLOW) {
            return;
        }
        Long start = MYSTIC_START.get();
        MYSTIC_START.remove();
        if (start == null) {
            return;
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        if (elapsedMs >= 250L) {
            MYSTIC_LOGGER.info(
                    "Structure {} at {} (height accessor {}, result {}) took {} ms",
                    this.getClass().getName(),
                    context.chunkPos(),
                    context.heightAccessor().getHeight(),
                    callback.getReturnValue().isPresent(),
                    elapsedMs
            );
        }
    }

    @ModifyVariable(
            method = "findValidGenerationPoint",
            at = @At("HEAD"),
            argsOnly = true,
            index = 1
    )
    private static Structure.GenerationContext mysticmonstrosityfixes$boundedStructureContext(
            Structure.GenerationContext context
    ) {
        LevelHeightAccessor height = context.heightAccessor();
        if (height.getHeight() <= MYSTIC_MIN_CUBIC_HEIGHT) {
            return context;
        }

        int anchor;
        int depth;
        int above;
        Integer nearest = CubicStructureSearchAnchor.nearestY();
        if (nearest != null) {
            anchor = nearest;
            depth = MYSTIC_NEAREST_DEPTH;
            above = MYSTIC_NEAREST_ABOVE;
        } else {
            if (!MYSTIC_BOUND_NORMAL_GENERATION) {
                return context;
            }
            anchor = mysticmonstrosityfixes$findLayerAnchor(context, height);
            if (anchor == MYSTIC_BIOME_SEARCH_FAILED) {
                return context;
            }
            if (anchor > MYSTIC_SURFACE_TOP) {
                depth = MYSTIC_SKY_DEPTH;
                above = MYSTIC_SKY_ABOVE;
            } else if (anchor < 0) {
                depth = MYSTIC_DEEP_DEPTH;
                above = MYSTIC_DEEP_ABOVE;
            } else {
                depth = MYSTIC_SURFACE_DEPTH;
                above = MYSTIC_SURFACE_ABOVE;
            }
        }

        // Keep the window on a 16-block boundary. Noise chunks round their cell origin down to
        // the cell height, and YungsAPI's aquifer override mask indexes from the raw minimum Y.
        int minY = Math.floorDiv(
                Math.max(height.getMinBuildHeight(), anchor - depth), 16) * 16;
        int maxY = Math.min(height.getMaxBuildHeight(),
                ((anchor + above + 15) >> 4) << 4);
        if (maxY - minY < 32) {
            return context;
        }

        return new Structure.GenerationContext(
                context.registryAccess(),
                context.chunkGenerator(),
                context.biomeSource(),
                context.randomState(),
                context.structureTemplateManager(),
                context.random(),
                context.seed(),
                context.chunkPos(),
                new StructureWindow(minY, maxY - minY),
                context.validBiome()
        );
    }

    /**
     * Find the vertical layer this structure belongs to. Walking out from sea level keeps the
     * common surface case cheap while still reaching the cavern and sky layers. Sampling the
     * biome source is a climate lookup, not a noise-column build, so the whole band costs a few
     * microseconds per step. When no sampled Y matches, fall back to a bounded window around sea
     * level instead of handing the structure the full cubic band again.
     */
    private static int mysticmonstrosityfixes$findLayerAnchor(
            Structure.GenerationContext context, LevelHeightAccessor height
    ) {
        try {
            int minY = Math.max(height.getMinBuildHeight(), context.chunkGenerator().getMinY());
            int maxY = Math.min(
                    height.getMaxBuildHeight(),
                    context.chunkGenerator().getMinY() + context.chunkGenerator().getGenDepth()) - 1;
            if (minY > maxY) {
                minY = height.getMinBuildHeight();
                maxY = height.getMaxBuildHeight() - 1;
            }
            int seaLevel = Mth.clamp(context.chunkGenerator().getSeaLevel(), minY, maxY);
            int quartX = QuartPos.fromBlock(context.chunkPos().getMiddleBlockX());
            int quartZ = QuartPos.fromBlock(context.chunkPos().getMiddleBlockZ());
            for (int offset = 0; ; offset += MYSTIC_BIOME_SEARCH_STEP) {
                int below = seaLevel - offset;
                if (below >= minY && mysticmonstrosityfixes$validBiome(context, quartX, quartZ, below)) {
                    return below;
                }
                int above = seaLevel + offset;
                if (above != below && above <= maxY
                        && mysticmonstrosityfixes$validBiome(context, quartX, quartZ, above)) {
                    return above;
                }
                if (below < minY && above > maxY) {
                    return seaLevel;
                }
            }
        } catch (RuntimeException exception) {
            // A custom generator or biome source may not support arbitrary vertical lookups. Leave
            // the context alone rather than guessing at a window.
            return MYSTIC_BIOME_SEARCH_FAILED;
        }
    }

    private static boolean mysticmonstrosityfixes$validBiome(
            Structure.GenerationContext context, int quartX, int quartZ, int blockY
    ) {
        return context.validBiome().test(
                mysticmonstrosityfixes$cachedBiome(context, quartX, quartZ, blockY));
    }

    /**
     * Every structure in a chunk samples the same biome column while it looks for its layer.
     * Without a cache that is one climate lookup per structure per 128-block step, which was
     * 8.7 seconds of a 110-second structure-start profile in a large pack. The cache is per
     * thread and is discarded as soon as the chunk, biome source or random state changes.
     */
    private static Holder<Biome> mysticmonstrosityfixes$cachedBiome(
            Structure.GenerationContext context, int quartX, int quartZ, int blockY
    ) {
        long chunkPos = context.chunkPos().toLong();
        CachedBiomeColumn cache = MYSTIC_BIOME_COLUMN.get();
        if (cache == null || !cache.matches(context.biomeSource(), context.randomState(), chunkPos)) {
            cache = new CachedBiomeColumn(
                    context.biomeSource(), context.randomState(), chunkPos);
            MYSTIC_BIOME_COLUMN.set(cache);
        }

        Holder<Biome> biome = cache.get(blockY);
        if (biome == null) {
            biome = context.biomeSource().getNoiseBiome(
                    quartX, QuartPos.fromBlock(blockY), quartZ, context.randomState().sampler());
            cache.put(blockY, biome);
        }
        return biome;
    }
}
