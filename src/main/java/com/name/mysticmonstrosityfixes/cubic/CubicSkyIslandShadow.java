package com.name.mysticmonstrosityfixes.cubic;

import com.name.mysticmonstrosityfixes.MysticMixinConfig;
import dev.fallingcloud.bettercubicchunks.chunk.CubicColumnState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Builds the custom sky-light pattern used under Cubic sky islands.
 * <p>
 * Better Cubic Chunks normally removes sky light all the way down a column when a sky island is
 * above it. That leaves the air between the island and the ground completely dark. For the client
 * light data we instead give each sky island a bounded shadow, then light the air below it until
 * the ground. The ground and anything below it keep their normal lighting, so caves stay dark.
 * <p>
 * Only the island's own underside starts the long shadow. A tree under the island is an ordinary
 * light blocker: its leaves shade the blocks below it through their light-block value instead of
 * restarting another whole-column shadow. Cubes above the island's underside are left untouched
 * because their local light (island surface, tree canopy, open sky) is already correct.
 */
public final class CubicSkyIslandShadow {

    /**
     * Top of the Cubic preset's normal surface band.
     */
    public static final int SURFACE_TOP = 320;

    /**
     * Bottom of the Cubic preset's sky-island band. Trees and player builds can stick out a little
     * above {@link #SURFACE_TOP}; those are not sky islands and must not cast a whole-column
     * shadow. The preset's sky layer starts at Y 2048 and its islands sit around Y 2700.
     */
    public static final int SKY_ISLAND_MIN = 2048;

    /**
     * Shadow length in blocks. The default is 12 Cubic cubes (12 × 16 blocks).
     */
    public static final int DEPTH = Math.max(0,
            MysticMixinConfig.getInt("mixin.fixes.bettercubicchunks_sky_shadow_depth"));

    private static final int UNKNOWN = Integer.MIN_VALUE;
    private static final int NO_ISLAND = Integer.MAX_VALUE;

    /**
     * How far above a cube to look for local shade. If a canopy is higher than that, the air
     * between it and the cube would be dominated by side light rather than a vertical shadow.
     */
    private static final int SHADE_SCAN = 16;

    private static final Map<LevelChunk, int[]> GROUND = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<LevelChunk, int[]> ISLAND_BOTTOM = Collections.synchronizedMap(new WeakHashMap<>());

    private CubicSkyIslandShadow() {
    }

    public static boolean hasSkyIslandAbove(CubicColumnState state, int baseY, int x, int z) {
        int top = state == null ? UNKNOWN : state.occlusionHeight(x, z);
        return top > SKY_ISLAND_MIN && top > baseY;
    }

    /**
     * Replaces the under-island part of one column with the shadow pattern. Values at or above the
     * island's underside are left alone.
     *
     * @return true when the layer was changed
     */
    public static boolean fillColumn(
            LevelChunk column, LevelChunkSection section, DataLayer layer, int baseY, int x, int z,
            CubicColumnState state
    ) {
        int ground = groundY(column, x, z);
        if (ground != UNKNOWN) {
            if (baseY + 15 < ground) {
                // Below the ground: leave the normal cave light alone.
                return false;
            }
        } else if (baseY <= SURFACE_TOP) {
            // The ground section is not loaded and this cube is not in the sky; do not light a
            // possible cave just because we cannot see the surface above it.
            return false;
        }

        int islandBottom = islandBottom(column, state, x, z);
        if (islandBottom == NO_ISLAND || baseY > islandBottom) {
            // No island under this cube, or the cube is above the island's underside. Its server
            // light already describes the island surface, canopy or open sky correctly.
            return false;
        }

        // This column may share a cube with a lit island edge or a tree canopy. Only rebuild the
        // part below the island when BCC sent no light there, so real shading is never replaced.
        for (int y = 15; y >= 0; y--) {
            int worldY = baseY + y;
            if (ground != UNKNOWN && worldY < ground) {
                break;
            }
            if (worldY < islandBottom && layer.get(x, y, z) != 0) {
                return false;
            }
        }

        int shadowBottom = islandBottom - DEPTH;
        int shade = baseY + 15 < shadowBottom
                ? shadeAbove(column, baseY, x, z, shadowBottom)
                : 0;

        BlockGetter level = column.getLevel();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int baseX = column.getPos().getMinBlockX();
        int baseZ = column.getPos().getMinBlockZ();
        boolean changed = false;

        for (int y = 15; y >= 0; y--) {
            int worldY = baseY + y;
            if (ground != UNKNOWN && worldY < ground) {
                break;
            }
            if (worldY >= islandBottom) {
                // Island body and everything above it keep whatever local light they already got.
                continue;
            }

            BlockState block = section.getBlockState(x, y, z);
            int light;
            if (worldY >= shadowBottom) {
                // Bounded shadow directly below the island.
                light = 0;
                shade = 0;
            } else {
                int blockLight = block.isAir()
                        ? 0
                        : block.getLightBlock(level, pos.set(baseX + x, worldY, baseZ + z));
                if (blockLight >= 15) {
                    // Opaque block: no sky light reaches below it.
                    light = 0;
                    shade = 15;
                } else {
                    // Leaves, water and similar light-filtering blocks reduce the level by their
                    // light-block value; open air below them keeps the remaining level.
                    shade = Math.min(15, shade + Math.max(0, blockLight));
                    light = 15 - shade;
                }
            }

            if (layer.get(x, y, z) != light) {
                layer.set(x, y, z, light);
                changed = true;
            }

            if (ground != UNKNOWN && worldY == ground) {
                break;
            }
        }
        return changed;
    }

    /**
     * Shade carried into the top of a cube by a canopy or overhang just above it.
     */
    private static int shadeAbove(LevelChunk column, int baseY, int x, int z, int shadowBottom) {
        int top = Math.min(baseY + 15 + SHADE_SCAN, shadowBottom - 1);
        if (top < baseY + 16) {
            return 0;
        }

        BlockGetter level = column.getLevel();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int baseX = column.getPos().getMinBlockX();
        int baseZ = column.getPos().getMinBlockZ();
        int shade = 0;
        for (int y = baseY + 16; y <= top; y++) {
            BlockState block = column.getBlockState(pos.set(baseX + x, y, baseZ + z));
            if (block.isAir()) {
                continue;
            }
            int blockLight = block.getLightBlock(level, pos);
            if (blockLight >= 15) {
                return 15;
            }
            shade = Math.min(15, shade + Math.max(0, blockLight));
        }
        return shade;
    }

    /**
     * Lowest block of the highest solid island mass in the column. This is the underside that the
     * bounded shadow starts from. Ordinary solids below the island (a tree, a floating platform)
     * are deliberately not considered shadow origins.
     */
    public static int islandBottom(LevelChunk column, CubicColumnState state, int x, int z) {
        int source = state == null ? UNKNOWN : state.occlusionHeight(x, z);
        if (source == UNKNOWN || source <= SKY_ISLAND_MIN) {
            return NO_ISLAND;
        }

        int[] cache = ISLAND_BOTTOM.computeIfAbsent(column, ignored -> {
            int[] result = new int[256];
            Arrays.fill(result, UNKNOWN);
            return result;
        });
        int index = z << 4 | x;
        int known = cache[index];
        if (known != UNKNOWN) {
            return known;
        }

        int minY = Math.max(column.getMinBuildHeight(), SKY_ISLAND_MIN);
        int y = Math.min(source - 1, column.getMaxBuildHeight() - 1);
        int baseX = column.getPos().getMinBlockX();
        int baseZ = column.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        while (y >= minY && !isSolid(column.getBlockState(pos.set(baseX + x, y, baseZ + z)))) {
            y--;
        }
        if (y < minY) {
            cache[index] = NO_ISLAND;
            return NO_ISLAND;
        }

        int bottom = y;
        for (y--; y >= minY && isSolid(column.getBlockState(pos.set(baseX + x, y, baseZ + z))); y--) {
            bottom = y;
        }
        cache[index] = bottom;
        return bottom;
    }

    /**
     * Highest solid block at or below the normal surface band. Cached per chunk because a cube
     * payload asks for all 256 columns, and the same chunk sends many cubes.
     */
    public static int groundY(LevelChunk chunk, int x, int z) {
        int[] heights = GROUND.computeIfAbsent(chunk, ignored -> {
            int[] result = new int[256];
            Arrays.fill(result, UNKNOWN);
            return result;
        });
        int index = z << 4 | x;
        int known = heights[index];
        if (known != UNKNOWN) {
            return known;
        }

        int minY = Math.max(chunk.getMinBuildHeight(), 0);
        int maxY = Math.min(SURFACE_TOP, chunk.getMaxBuildHeight() - 1);
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        int found = UNKNOWN;
        for (int y = maxY; y >= minY; y--) {
            if (isSolid(chunk.getBlockState(new BlockPos(baseX + x, y, baseZ + z)))) {
                found = y;
                break;
            }
        }
        heights[index] = found;
        return found;
    }

    private static boolean isSolid(BlockState state) {
        return !state.isAir() && state.canOcclude();
    }
}
