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
 * never turns it on. Fast flight otherwise leaves the client held at the destination while columns
 * and cubes trickle in at the normal rate.
 * <p>
 * A far teleport is different: it wants an entirely new view at once. Bursting 2048 cubes per tick
 * queues tens of thousands of cube packets faster than the client can process them, and the client
 * cannot run its tick until it drains that queue. The result is a multi-minute freeze followed by
 * BCC's normal held-player wait. Only burst for small view shifts (fast flight and short hops);
 * let a large teleport stream at {@code cubesSentPerTick} so the client keeps ticking and the
 * centre cubes arrive first.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.server.PlayerCubeSender", remap = false)
public class BetterCubicChunksBurstFix {

    /**
     * A 16-cube shift is 256 blocks. Anything larger is treated as a far teleport, not movement.
     */
    private static final int MAX_BURST_SHIFT = 16;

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
        int shift = Math.max(dx, Math.max(dy, dz));
        if (shift > 1 && shift <= MAX_BURST_SHIFT) {
            ((PlayerCubeSender) (Object) this).burst();
        }
    }
}
