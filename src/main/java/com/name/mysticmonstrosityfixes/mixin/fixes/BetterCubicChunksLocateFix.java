package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.mojang.datafixers.util.Pair;
import dev.fallingcloud.bettercubicchunks.worldgen.LayeredBiomeSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/**
 * `/locate biome` returns the first matching biome-layer sample. For the Cubic preset that is
 * usually the layer boundary: Y 2048 for sky biomes and Y -320 for caverns. Those positions are
 * air, not land, so teleporting to a locate result drops the player into void. If the found column
 * has no solid terrain, search nearby columns for one and return real terrain instead.
 * <p>
 * The search itself is also bounded. Vanilla asks for 6400 blocks with a 32-block grid; the layered
 * source samples every matching layer's Y values for each column, so a rare biome can spend many
 * seconds scanning the whole area before reporting that it does not exist.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.worldgen.LayeredBiomeSource", remap = false)
public class BetterCubicChunksLocateFix {
    private static final int SEARCH_RADIUS = 2048;
    private static final int SEARCH_STEP = 64;
    private static final int VERTICAL_STEP = 8;
    /**
     * /locate biome asks for a 6400-block radius with a 32-block grid. A cubic layered source
     * samples several Y levels per column, and a rare or absent biome scans every column before
     * returning, which stalls the server for many seconds. Cap the search by default; raise it
     * with -Dmysticmonstrosityfixes.cubicBiomeSearchRadius=N when a pack really needs a farther
     * locate.
     */
    private static final int MAX_CUBIC_BIOME_RADIUS = Math.max(32,
            Integer.getInteger("mysticmonstrosityfixes.cubicBiomeSearchRadius", 2048));
    /**
     * Every density probe is a full noise-router evaluation. A locate with thousands of matching
     * columns could otherwise stall the server for seconds, which is worse than returning the
     * layer boundary. Validate a bounded number of candidates and then stop.
     */
    private static final int MAX_TERRAIN_CHECKS = 96;

    @ModifyVariable(
            method = "findClosestBiome3d",
            at = @At("HEAD"),
            argsOnly = true,
            index = 2,
            remap = false
    )
    private static int mysticmonstrosityfixes$capBiomeSearchRadius(int radius) {
        return Math.min(radius, MAX_CUBIC_BIOME_RADIUS);
    }

    @Inject(method = "findClosestBiome3d", at = @At("RETURN"), cancellable = true, remap = false)
    private void mysticmonstrosityfixes$snapLocateToTerrain(
            BlockPos pos,
            int radius,
            int horizontalStep,
            int verticalStep,
            Predicate<Holder<Biome>> predicate,
            Climate.Sampler sampler,
            LevelReader level,
            CallbackInfoReturnable<Pair<BlockPos, Holder<Biome>>> callback
    ) {
        Pair<BlockPos, Holder<Biome>> result = callback.getReturnValue();
        if (result == null || !(level instanceof ServerLevel server)) {
            return;
        }
        BlockPos found = result.getFirst();
        int y = found.getY();
        if (y >= 0 && y < 128) {
            return;
        }
        LayeredBiomeSource self = (LayeredBiomeSource) (Object) this;
        LayeredBiomeSource.Layer layer = self.layerFor(y);
        if (!(layer.source() instanceof MultiNoiseBiomeSource)) {
            return;
        }
        try {
            RandomState randomState = server.getChunkSource().randomState();
            DensityFunction density = randomState.router().finalDensity();
            int minY = Math.max(layer.minY() + 1, level.getMinBuildHeight() + 1);
            int maxY = Math.min(layer.maxY() - 1, level.getMaxBuildHeight() - 2);
            if (y >= 2048) {
                maxY = Math.min(maxY, 3584);
            }

            Terrain foundTerrain = terrainAt(density, found.getX(), found.getZ(), minY, maxY);
            if (foundTerrain != null && predicate.test(self.getNoiseBiome(
                    QuartPos.fromBlock(found.getX()), QuartPos.fromBlock(foundTerrain.y()), QuartPos.fromBlock(found.getZ()), sampler))) {
                callback.setReturnValue(Pair.of(new BlockPos(found.getX(), foundTerrain.y(), found.getZ()), result.getSecond()));
                return;
            }

            int steps = Math.max(1, Math.min(radius, SEARCH_RADIUS) / SEARCH_STEP);
            int checks = 0;
            for (BlockPos offset : BlockPos.spiralAround(BlockPos.ZERO, steps, Direction.EAST, Direction.SOUTH)) {
                int x = found.getX() + offset.getX() * SEARCH_STEP;
                int z = found.getZ() + offset.getZ() * SEARCH_STEP;
                Holder<Biome> biome = self.getNoiseBiome(
                        QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), sampler);
                if (!predicate.test(biome)) {
                    continue;
                }
                if (++checks > MAX_TERRAIN_CHECKS) {
                    break;
                }
                Terrain terrain = terrainAt(density, x, z, minY, maxY);
                if (terrain != null) {
                    BlockPos adjusted = new BlockPos(x, terrain.y(), z);
                    Holder<Biome> adjustedBiome = self.getNoiseBiome(
                            QuartPos.fromBlock(x), QuartPos.fromBlock(terrain.y()), QuartPos.fromBlock(z), sampler);
                    if (predicate.test(adjustedBiome)) {
                        callback.setReturnValue(Pair.of(adjusted, adjustedBiome));
                        return;
                    }
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // Leave the original result alone if the density lookup is not available.
        }
    }

    private static Terrain terrainAt(DensityFunction density, int x, int z, int minY, int maxY) {
        for (int candidate = maxY; candidate >= minY; candidate -= VERTICAL_STEP) {
            if (density.compute(new DensityFunction.SinglePointContext(x, candidate, z)) <= 0.0D) {
                continue;
            }
            int top = Math.min(candidate + VERTICAL_STEP, maxY + 1);
            for (int refine = top; refine >= candidate - VERTICAL_STEP && refine >= minY; refine--) {
                if (density.compute(new DensityFunction.SinglePointContext(x, refine, z)) > 0.0D
                        && density.compute(new DensityFunction.SinglePointContext(x, refine + 1, z)) <= 0.0D) {
                    return new Terrain(refine + 1);
                }
            }
        }
        return null;
    }

    private record Terrain(int y) {
    }
}
