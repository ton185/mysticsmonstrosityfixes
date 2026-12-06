package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.offgrid.OffgridCubeCompat;
import dev.tazer.offgrid.world.Cells;
import dev.tazer.offgrid.world.Overlay;
import dev.tazer.offgrid.world.OverlayTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Offgrid tracks overlay cells per column chunk and ticks every cell in a column while the column
 * is loaded. Better Cubic Chunks unloads individual cubes inside a loaded column, so Offgrid would
 * otherwise tick block entities and random ticks in cubes with no section data. BCC drops writes to
 * those cubes, which lets Offgrid believe a state change happened when it was discarded.
 * <p>
 * Skip overlay work until the cube containing the cell is loaded. Client rendering is guarded
 * separately in the client mixin set.
 */
@Pseudo
@Mixin(targets = "dev.tazer.offgrid.world.OverlayTicker", remap = false)
public class OffgridBccServerGuardFix {

    @Inject(method = "run", at = @At("HEAD"), cancellable = true, remap = false)
    private static void mysticmonstrosityfixes$skipUnloadedCube(Level level, OverlayTicker.Job job, CallbackInfo callback) {
        if (!OffgridCubeCompat.isCubeLoaded(level, job.host())) {
            callback.cancel();
        }
    }

    @Redirect(
            method = "tickOverlays",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/tazer/offgrid/world/Overlay;materialize(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"
            ),
            require = 0,
            remap = false
    )
    private static BlockEntity mysticmonstrosityfixes$materializeOnlyInLoadedCube(
            Overlay overlay, Level level, BlockPos host
    ) {
        return OffgridCubeCompat.isCubeLoaded(level, host) ? overlay.materialize(level, host) : null;
    }

    @Redirect(
            method = "runScheduledTicks",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/tazer/offgrid/world/Cells;find(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;I)Ldev/tazer/offgrid/world/Overlay;"
            ),
            require = 0,
            remap = false
    )
    private static Overlay mysticmonstrosityfixes$skipScheduledTickInUnloadedCube(
            BlockGetter getter, BlockPos pos, int id
    ) {
        return getter instanceof Level level && OffgridCubeCompat.isCubeLoaded(level, pos) ? Cells.find(getter, pos, id) : null;
    }

    @Redirect(
            method = "runEvents",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/tazer/offgrid/world/Cells;find(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;I)Ldev/tazer/offgrid/world/Overlay;"
            ),
            require = 0,
            remap = false
    )
    private static Overlay mysticmonstrosityfixes$skipEventInUnloadedCube(
            BlockGetter getter, BlockPos pos, int id
    ) {
        return getter instanceof Level level && OffgridCubeCompat.isCubeLoaded(level, pos) ? Cells.find(getter, pos, id) : null;
    }

    @Redirect(
            method = "runRevalidations",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;hasChunkAt(Lnet/minecraft/core/BlockPos;)Z"),
            require = 0,
            remap = false
    )
    private static boolean mysticmonstrosityfixes$hasRevalidationCube(ServerLevel level, BlockPos pos) {
        return OffgridCubeCompat.isCubeLoaded(level, pos);
    }

    @Redirect(
            method = "runUndersides",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;hasChunkAt(Lnet/minecraft/core/BlockPos;)Z"),
            require = 0,
            remap = false
    )
    private static boolean mysticmonstrosityfixes$hasUndersideCube(ServerLevel level, BlockPos pos) {
        return OffgridCubeCompat.isCubeLoaded(level, pos);
    }

    @Redirect(
            method = "runUncovers",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;hasChunkAt(Lnet/minecraft/core/BlockPos;)Z"),
            require = 0,
            remap = false
    )
    private static boolean mysticmonstrosityfixes$hasUncoverCube(ServerLevel level, BlockPos pos) {
        return OffgridCubeCompat.isCubeLoaded(level, pos);
    }

    @Redirect(
            method = "runPromotions",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;hasChunkAt(Lnet/minecraft/core/BlockPos;)Z"),
            require = 0,
            remap = false
    )
    private static boolean mysticmonstrosityfixes$hasPromotionCube(ServerLevel level, BlockPos pos) {
        return OffgridCubeCompat.isCubeLoaded(level, pos);
    }
}
