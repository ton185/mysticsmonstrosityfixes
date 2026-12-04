package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.fallingcloud.bettercubicchunks.core.CubicDimensions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.PlayerChunkSender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cubic dimensions send a small column packet first and then the 16x16x16 cubes. Column sending
 * still goes through vanilla's {@link PlayerChunkSender}, where mods such as Chunk Sending clamp
 * the rate to a handful of columns per tick. A teleport across the sky then waits several seconds
 * for the columns alone before any cube can be sent, and fast flight can outrun the queue.
 * <p>
 * Cubic dimensions need their columns promptly; the cube sender has its own budget. Use a higher
 * per-tick column budget for cubic levels only, after Chunk Sending's HEAD injection has run.
 * The lower mixin priority makes this callback sit after Chunk Sending's clamp in the merged
 * method, which is the order needed to replace the clamped value.
 */
@Mixin(value = PlayerChunkSender.class, priority = 900)
public class BetterCubicChunksColumnSendSpeedFix {

    @Shadow
    private float desiredChunksPerTick;

    @Inject(method = "sendNextChunks", at = @At("HEAD"))
    private void mysticmonstrosityfixes$raiseCubicColumnBudget(ServerPlayer player, CallbackInfo callback) {
        // Chunk Sending's dedicated-server clamp is exactly 15. Leave a lower client-requested
        // rate alone; only replace the clamp itself. Singleplayer uses 45 and is left as-is.
        if (this.desiredChunksPerTick == 15.0F && CubicDimensions.isCubic(player.serverLevel())) {
            this.desiredChunksPerTick = 64.0F;
        }
    }
}
