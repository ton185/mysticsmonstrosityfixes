package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.fallingcloud.bettercubicchunks.core.CubicDimensions;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Unclaimed Chunks Regenerator deletes vanilla column region data so the next load regenerates
 * the column. Cubic chunks keep their blocks in Better Cubic Chunks' separate cube storage, so the
 * wipe leaves the old cubes behind and the fresh column does not match them: holes, stale
 * underground terrain and missing sky islands.
 * <p>
 * Do not run that wipe in a cubic dimension. This only blocks the queue processor; the mod's
 * normal timestamp bookkeeping and commands stay available.
 */
@Pseudo
@Mixin(targets = "com.agent.unclaimedchunkregen.engine.ChunkRegenEngine", remap = false)
public class UnclaimedChunkRegenCubicFix {

    @Inject(method = "processDimensionQueue", at = @At("HEAD"), cancellable = true, remap = false)
    private static void mysticmonstrosityfixes$skipCubicDimensions(
            ServerLevel level, int budget, CallbackInfoReturnable<Integer> callback
    ) {
        if (CubicDimensions.isCubic(level)) {
            callback.setReturnValue(0);
        }
    }
}
