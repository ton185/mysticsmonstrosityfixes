package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * YUNG's Better Mineshafts builds a vertical entrance from the mineshaft's start Y up to the
 * surface. It finds that surface with {@code SurfaceHelper.getSurfaceHeight}, which scans from the
 * chunk's maximum build height down. In a cubic dimension that is the top of the whole cubic
 * column, so a sky island at Y 2300 is treated as the surface and the entrance climbs all the way
 * to it.
 * <p>
 * Better Mineshafts is an underground structure, and its start Y is chosen between -55 and 30.
 * The surface it needs is the normal overworld surface band, not a sky layer. Bound the scan to
 * that band before looking for the first non-air block; below the cap the normal terrain surface
 * is found as before. Shells and sky islands above the cap are ignored, so the entrance stops at
 * the real ground instead of crossing thousands of blocks of air.
 */
@Pseudo
@Mixin(targets = "com.yungnickyoung.minecraft.bettermineshafts.world.generator.pieces.VerticalEntrance", remap = false)
public class YungsBetterMineshaftsSurfaceFix {

    /**
     * Top of the Cubic preset's normal surface layer. Sky layers start above it.
     */
    private static final int MYSTIC_SURFACE_TOP = 320;

    @Redirect(
            method = "determineDirection",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/yungnickyoung/minecraft/yungsapi/world/util/SurfaceHelper;getSurfaceHeight(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/server/level/ColumnPos;)I"
            ),
            require = 0,
            remap = false
    )
    private static int mysticmonstrosityfixes$boundedSurfaceHeight(ChunkAccess chunk, ColumnPos pos) {
        int minY = Math.max(chunk.getMinBuildHeight(), 0);
        int maxY = Math.min(chunk.getMaxBuildHeight() - 1, MYSTIC_SURFACE_TOP);
        if (maxY < minY) {
            return 1;
        }

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(pos.x(), maxY, pos.z());
        for (int y = maxY; y >= minY; --y) {
            if (!chunk.getBlockState(cursor).isAir()) {
                return y;
            }
            cursor.move(Direction.DOWN);
        }
        return 1;
    }
}
