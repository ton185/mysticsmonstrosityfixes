package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.offgrid.client.OffgridCubeCompatClient;
import dev.tazer.offgrid.world.OverlayTicker;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client-side counterpart to the server cube guard. BCC can remove a cube while keeping its
 * column, so Offgrid must not tick an overlay whose cube is no longer on the client.
 */
@Pseudo
@Mixin(targets = "dev.tazer.offgrid.world.OverlayTicker", priority = 1100, remap = false)
public class OffgridBccClientTickFix {

    @Inject(method = "run", at = @At("HEAD"), cancellable = true, remap = false)
    private static void mysticmonstrosityfixes$skipUnloadedClientCube(
            Level level, OverlayTicker.Job job, CallbackInfo callback
    ) {
        if (!OffgridCubeCompatClient.isCubeLoaded(level, job.host())) {
            callback.cancel();
        }
    }
}
