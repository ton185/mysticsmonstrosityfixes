package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * BCC needs a ground estimate for a column before it decides which deep cubes are buried. It gets
 * that estimate by sampling the noise density across the whole generation band, and it does this
 * while the column is being constructed, before the column is visible to the chunk map.
 * <p>
 * On the layered Cubic preset this band is Y -16384..3584, so a teleport into new terrain makes
 * generation walk thousands of blocks of density for each of the nine samples. The destination
 * column cannot be sent until that scan finishes, and a far teleport can spend minutes waiting for
 * it. For a column that is not loaded yet there is no useful answer anyway: report it as unknown
 * and let the normal cube loader run. Cubes above the unknown ground are treated as visible, which
 * is the safe direction; once the column exists the regular bounded scan can fill the estimate in.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.server.CubicServerLevel", remap = false)
public abstract class BetterCubicChunksSurfaceScanFix {

    @Shadow
    private ServerLevel level;

    @Shadow
    public abstract ChunkAccess columnAt(int chunkX, int chunkZ);

    @Inject(method = "columnGroundRange", at = @At("HEAD"), cancellable = true, remap = false)
    private void mysticmonstrosityfixes$skipUnloadedGroundRange(
            int chunkX, int chunkZ, CallbackInfoReturnable<int[]> callback
    ) {
        if (this.mysticmonstrosityfixes$unknownColumn(chunkX, chunkZ)) {
            callback.setReturnValue(null);
        }
    }

    @Inject(method = "columnSurface", at = @At("HEAD"), cancellable = true, remap = false)
    private void mysticmonstrosityfixes$skipUnloadedSurface(
            int chunkX, int chunkZ, CallbackInfoReturnable<Integer> callback
    ) {
        if (this.mysticmonstrosityfixes$unknownColumn(chunkX, chunkZ)) {
            callback.setReturnValue(Integer.MIN_VALUE);
        }
    }

    private boolean mysticmonstrosityfixes$unknownColumn(int chunkX, int chunkZ) {
        // The expensive call comes from chunk construction on a worldgen worker. Do not touch
        // the chunk map from there; a column being built is unknown by definition.
        return !this.level.getServer().isSameThread() || this.columnAt(chunkX, chunkZ) == null;
    }
}
