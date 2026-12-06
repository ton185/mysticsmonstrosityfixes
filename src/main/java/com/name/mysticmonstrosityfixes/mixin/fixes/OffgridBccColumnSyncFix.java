package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.fallingcloud.bettercubicchunks.server.CubicServerLevel;
import dev.tazer.offgrid.world.OffgridEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Offgrid sends its cell attachment to the client from a TAIL injection on
 * {@code PlayerChunkSender.sendChunk}. Better Cubic Chunks cancels that method at HEAD and sends
 * its own cubic column payload instead, so Offgrid's injection never runs and clients in cubic
 * dimensions receive no cell data. BCC calls {@code onColumnSent} after the column payload;
 * send the Offgrid data there, in packet order after the column the client needs to attach it to.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.server.CubicServerLevel", remap = false)
public class OffgridBccColumnSyncFix {

    @Inject(method = "onColumnSent", at = @At("TAIL"), remap = false)
    private void mysticmonstrosityfixes$sendOffgridCells(ServerPlayer player, ChunkPos pos, CallbackInfo callback) {
        CubicServerLevel cubic = (CubicServerLevel) (Object) this;
        LevelChunk chunk = cubic.liveColumnFor(pos.toLong());
        if (chunk != null) {
            OffgridEvents.onChunkSent(player, cubic.level(), chunk);
        }
    }
}
