package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.fallingcloud.bettercubicchunks.server.gen.CubeGenRegion;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Better Cubic Chunks inherits vanilla's column heightmaps while decorating a cube. The live
 * heightmap tracks the highest block in the whole cubic column, so it can point at a sky island
 * instead of the layer being decorated. For sky and underground cubes that makes heightmap-placed
 * features (sky trees/grass/flowers, cavern mushrooms) land on another layer or fail to find a
 * valid position. It also breaks the surface layer when a sky island is above it: the copied
 * heightmap points at the island at Y 2300, the surface cube cannot write that high, and the land
 * below loses its grass and trees.
 * <p>
 * Compute the height from the cube window instead: the top solid block that has air above it.
 * That is the sky island top, the normal surface, and the cave floor, not the cave ceiling or a
 * higher cube. A surface window keeps its copied heightmap while that height is still inside the
 * surface band, so ordinary surface cubes are not scanned; only a column whose height was raised
 * above the band by a sky island is recomputed. The air-only band between the surface and the sky
 * layer has nothing to decorate and is left alone.
 * <p>
 * The scan is cached per generation region and column. Feature placement asks for the same column
 * many times, and a sky window can span dozens of sections; without the cache every query walked
 * the whole window. Column writes clear the entry so later features see the placed blocks.
 */
@Mixin(WorldGenRegion.class)
public class BetterCubicChunksHeightmapFix {

    private static final int UNKNOWN = Integer.MIN_VALUE;
    private static final int TYPES = Heightmap.Types.values().length;
    /**
     * The Cubic preset's normal surface layer ends at Y 320 (section 20). Air cubes between there
     * and the sky layer at section 128 have no terrain for a heightmap feature.
     */
    private static final int SURFACE_TOP_SECTION = 20;
    private static final Map<WorldGenRegion, Long2ObjectOpenHashMap<int[]>> HEIGHTS =
            Collections.synchronizedMap(new WeakHashMap<>());

    @Inject(method = "getHeight", at = @At("HEAD"), cancellable = true)
    private void mysticmonstrosityfixes$cubeHeight(
            Heightmap.Types type, int x, int z, CallbackInfoReturnable<Integer> callback
    ) {
        if (!((Object) this instanceof CubeGenRegion region) || region.band() != null) {
            return;
        }
        int minSection = region.window().minSectionY();
        int maxSection = region.window().maxSectionY();
        if (minSection >= 128) {
            // Sky layer.
        } else if (maxSection < 0) {
            // Underground layer: the copied heightmap is at the surface or a sky island.
        } else if (minSection <= SURFACE_TOP_SECTION) {
            // Surface layer. The copied heightmap is correct while it still points into the
            // surface band; a sky island above the band raises it out of the window and leaves
            // the land below undecorated unless this column is recomputed.
            int liveHeight = region.getChunk(x, z).getHeight(type, x, z);
            if (liveHeight <= (SURFACE_TOP_SECTION << 4) + 16) {
                return;
            }
        } else {
            // Air between the normal surface band and the sky layer.
            return;
        }

        int[] heights = heights(region, x, z);
        int slot = type.ordinal();
        int cached = heights[slot];
        if (cached != UNKNOWN) {
            callback.setReturnValue(cached);
            return;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minY = minSection << 4;
        int maxY = (maxSection << 4) + 15;
        int result = minY;
        for (int y = maxY; y >= minY; y--) {
            BlockState state = region.getBlockState(pos.set(x, y, z));
            if (!type.isOpaque().test(state)) {
                continue;
            }
            BlockState above = region.getBlockState(pos.set(x, y + 1, z));
            BlockState below = region.getBlockState(pos.set(x, y - 1, z));
            if (!type.isOpaque().test(above) && type.isOpaque().test(below)) {
                result = y + 1;
                break;
            }
        }
        heights[slot] = result;
        callback.setReturnValue(result);
    }

    /**
     * A write can change the top block of any heightmap in that column. Drop the cached column so
     * the next query rescans it. The cache is only populated for surface, sky and cavern passes;
     * the air band above the surface returns before touching it.
     */
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"))
    private void mysticmonstrosityfixes$forgetWrittenColumn(
            BlockPos pos, BlockState state, int flags, int recursionLeft, CallbackInfoReturnable<Boolean> callback
    ) {
        Long2ObjectOpenHashMap<int[]> region = HEIGHTS.get((WorldGenRegion) (Object) this);
        if (region != null) {
            region.remove(columnKey(pos.getX(), pos.getZ()));
        }
    }

    private static int[] heights(CubeGenRegion region, int x, int z) {
        Long2ObjectOpenHashMap<int[]> map = HEIGHTS.computeIfAbsent(region, ignored -> new Long2ObjectOpenHashMap<>());
        long key = columnKey(x, z);
        int[] heights = map.get(key);
        if (heights == null) {
            heights = new int[TYPES];
            Arrays.fill(heights, UNKNOWN);
            map.put(key, heights);
        }
        return heights;
    }

    private static long columnKey(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }
}
