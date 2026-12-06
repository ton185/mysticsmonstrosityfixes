package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.offgrid.client.OffgridCubeCompatClient;
import dev.tazer.offgrid.world.Overlay;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Offgrid renders every cell attachment in a column that is within horizontal range. In a cubic
 * world the column can stay while its individual cubes leave, so an overlay in an unloaded cube
 * would keep rendering. Let BCC's client cube state decide whether the overlay exists on screen.
 */
@Pseudo
@Mixin(targets = "dev.tazer.offgrid.client.OverlayBlockEntities", remap = false)
public class OffgridBccClientRenderFix {

    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/tazer/offgrid/world/Overlay;materialize(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"
            ),
            require = 0,
            remap = false
    )
    private static BlockEntity mysticmonstrosityfixes$renderOnlyInLoadedCube(
            Overlay overlay, Level level, BlockPos host
    ) {
        return OffgridCubeCompatClient.isCubeLoaded(level, host) ? overlay.materialize(level, host) : null;
    }
}
