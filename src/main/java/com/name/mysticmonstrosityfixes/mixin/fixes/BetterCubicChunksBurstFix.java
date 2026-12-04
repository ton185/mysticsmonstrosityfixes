package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.fallingcloud.bettercubicchunks.server.PlayerCubeSender;
import dev.fallingcloud.bettercubicchunks.server.tracking.CubeTrackingView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * BCC has a burst mode that raises the cube-send budget from 128 to 2048 per tick, but 0.1.9
 * never turns it on. A teleport or a fast flight then leaves the client held at the destination
 * while columns and cubes trickle in at the normal rate.
 * <p>
 * When a player's view centre moves more than one cube in a tick, start a burst. The burst ends by
 * itself once the pending cube queue is empty.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.server.PlayerCubeSender", remap = false)
public class BetterCubicChunksBurstFix {

    @Shadow
    private List<CubeTrackingView> views;

    @Inject(method = "setViews", at = @At("HEAD"), remap = false)
    private void mysticmonstrosityfixes$burstAfterBigMove(List<CubeTrackingView> next, CallbackInfo callback) {
        List<CubeTrackingView> current = this.views;
        if (current == null || current.isEmpty() || next == null || next.isEmpty()) {
            return;
        }
        CubeTrackingView before = current.get(0);
        CubeTrackingView after = next.get(0);
        int dx = Math.abs(before.centerX() - after.centerX());
        int dy = Math.abs(before.centerY() - after.centerY());
        int dz = Math.abs(before.centerZ() - after.centerZ());
        if (dx > 1 || dy > 1 || dz > 1) {
            ((PlayerCubeSender) (Object) this).burst();
        }
    }
}
