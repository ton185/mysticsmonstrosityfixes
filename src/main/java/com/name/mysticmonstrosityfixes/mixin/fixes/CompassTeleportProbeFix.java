package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Explorer's Compass and Nature's Compass teleport by scanning up and down from sea level with
 * {@code Level.getBlockState} until they find a free spot. The destination is a structure or biome
 * found by the compass, so its chunk is usually unloaded; the first block-state lookup then
 * generates a complete chunk (structure starts, features and lighting) on the server thread. Use
 * the noise column's surface height for unloaded destinations instead; the teleport itself loads
 * the destination chunk. Loaded destinations keep the original free-space scan.
 */
@Pseudo
@Mixin(targets = {
        "com.chaosthedude.explorerscompass.network.TeleportPacket",
        "com.chaosthedude.naturescompass.network.TeleportPacket"
}, remap = false)
public class CompassTeleportProbeFix {

    @Inject(method = "findValidTeleportHeight", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void mysticmonstrosityfixes$probeHeightWithoutChunk(
            Level level, int x, int z, CallbackInfoReturnable<Integer> callback
    ) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        BlockPos probe = new BlockPos(x, level.getSeaLevel(), z);
        if (level.hasChunkAt(probe)) {
            return;
        }

        int height = server.getChunkSource().getGenerator().getBaseHeight(
                x, z, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                server, server.getChunkSource().randomState());
        if (height <= level.getMinBuildHeight()) {
            height = level.getSeaLevel();
        }
        callback.setReturnValue(height);
    }
}
