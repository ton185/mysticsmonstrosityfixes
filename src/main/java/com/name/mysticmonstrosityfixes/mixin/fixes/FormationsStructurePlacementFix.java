package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.cubic.StructureWindow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Formations locates structures by asking the chunk generator for a surface height and then
 * building a noise column to inspect the blocks under it. With Better Cubic Chunks the column
 * height accessor spans the whole cubic generation band (Y -16384..3584 with the layered preset),
 * so every probe builds and scans a twenty-thousand-block column. A structure attempt samples five
 * corners, and several placement modes do it more than once, which is the long freeze when a far
 * teleport generates a Formations structure.
 * <p>
 * Remember the surface height Formations already asked for each corner, then build the inspection
 * column in a window around that height. Surface placements still check the real surface block;
 * underground placements still have a kilometre of rock below the surface to search. Vanilla
 * height dimensions are left untouched.
 */
@Pseudo
@Mixin(targets = "com.supermartijn642.formations.structure.StructurePlacement", remap = false)
public class FormationsStructurePlacementFix {

    private static final int MYSTIC_SURFACE_CACHE_DEPTH = 1024;
    private static final int MYSTIC_SURFACE_CACHE_ABOVE = 64;
    private static final int MYSTIC_FIND_FROM_TOP_DEPTH = 16;
    private static final int MYSTIC_FIND_FROM_TOP_ABOVE = 16;
    private static final int MYSTIC_MIN_CUBIC_HEIGHT = 2048;
    private static final ThreadLocal<Map<Long, Integer>> MYSTIC_SURFACE_HEIGHTS =
            ThreadLocal.withInitial(HashMap::new);

    @Inject(method = "findHeight", at = @At("HEAD"), remap = false)
    private static void mysticmonstrosityfixes$clearSurfaceCache(
            Structure.GenerationContext context, BoundingBox box,
            CallbackInfoReturnable<Optional<Integer>> callback
    ) {
        MYSTIC_SURFACE_HEIGHTS.get().clear();
    }

    @Redirect(
            method = {
                    "lambda$findFromTop$33",
                    "lambda$static$27",
                    "lambda$static$22",
                    "lambda$static$16",
                    "lambda$static$10",
                    "lambda$static$8",
                    "lambda$static$1"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getFirstOccupiedHeight(IILnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)I"
            ),
            require = 0,
            remap = false
    )
    private static int mysticmonstrosityfixes$rememberSurfaceHeight(
            ChunkGenerator generator, int x, int z, Heightmap.Types type,
            LevelHeightAccessor height, RandomState random
    ) {
        int surface = generator.getFirstOccupiedHeight(x, z, type, height, random);
        MYSTIC_SURFACE_HEIGHTS.get().put(ChunkPos.asLong(x, z), surface);
        return surface;
    }

    @Redirect(
            method = {
                    "lambda$static$27",
                    "lambda$static$22",
                    "lambda$static$16",
                    "lambda$static$10",
                    "lambda$static$8",
                    "lambda$static$1"
            },
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBaseColumn(IILnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)Lnet/minecraft/world/level/NoiseColumn;"
            ),
            require = 0,
            remap = false
    )
    private static NoiseColumn mysticmonstrosityfixes$boundedSurfaceColumn(
            ChunkGenerator generator, int x, int z, LevelHeightAccessor height, RandomState random
    ) {
        if (!(generator instanceof NoiseBasedChunkGenerator) || height.getHeight() <= MYSTIC_MIN_CUBIC_HEIGHT) {
            return generator.getBaseColumn(x, z, height, random);
        }
        Integer surface = MYSTIC_SURFACE_HEIGHTS.get().get(ChunkPos.asLong(x, z));
        if (surface == null) {
            return generator.getBaseColumn(x, z, height, random);
        }
        // Noise chunks round their cell origin down to the cell height. YungsAPI's aquifer
        // override mask indexes from the noise settings' raw min Y, so an unaligned window can
        // ask it for a negative bit. Keep the window on a 16-block boundary.
        int minY = Math.floorDiv(
                Math.max(height.getMinBuildHeight(), surface - MYSTIC_SURFACE_CACHE_DEPTH), 16) * 16;
        int maxY = Math.min(height.getMaxBuildHeight(),
                ((surface + MYSTIC_SURFACE_CACHE_ABOVE + 15) >> 4) << 4);
        if (maxY - minY < 32) {
            return generator.getBaseColumn(x, z, height, random);
        }
        return generator.getBaseColumn(x, z, new StructureWindow(minY, maxY - minY), random);
    }

    /**
     * Formations' surface placement only reads the block at the surface height from this column.
     * Building the full kilometre-deep inspection column there is wasted work, so give it a small
     * window around the height it is about to read. The underground placement lambdas keep the
     * deeper window above.
     */
    @Redirect(
            method = "lambda$findFromTop$35",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBaseColumn(IILnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)Lnet/minecraft/world/level/NoiseColumn;"
            ),
            require = 0,
            remap = false
    )
    private static NoiseColumn mysticmonstrosityfixes$surfaceBlockColumn(
            ChunkGenerator generator, int x, int z, LevelHeightAccessor height, RandomState random
    ) {
        if (!(generator instanceof NoiseBasedChunkGenerator)
                || (height.getHeight() <= MYSTIC_MIN_CUBIC_HEIGHT && !(height instanceof StructureWindow))) {
            return generator.getBaseColumn(x, z, height, random);
        }
        Integer surface = MYSTIC_SURFACE_HEIGHTS.get().get(ChunkPos.asLong(x, z));
        if (surface == null) {
            return generator.getBaseColumn(x, z, height, random);
        }
        int minY = Math.floorDiv(
                Math.max(height.getMinBuildHeight(), surface - MYSTIC_FIND_FROM_TOP_DEPTH), 16) * 16;
        int maxY = Math.min(height.getMaxBuildHeight(),
                ((surface + MYSTIC_FIND_FROM_TOP_ABOVE + 15) >> 4) << 4);
        if (surface < minY || surface >= maxY) {
            return generator.getBaseColumn(x, z, height, random);
        }
        return generator.getBaseColumn(x, z, new StructureWindow(minY, maxY - minY), random);
    }
}
