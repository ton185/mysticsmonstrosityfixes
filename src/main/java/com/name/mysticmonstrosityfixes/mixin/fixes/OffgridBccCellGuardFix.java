package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.offgrid.OffgridCubeCompat;
import dev.tazer.offgrid.world.Cell;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.UnaryOperator;

/**
 * Runtime Offgrid edits go through {@code Cells.apply}. Do not create a cell for a position in a
 * cube BCC has unloaded: the block write will be dropped, leaving a ghost overlay behind.
 */
@Pseudo
@Mixin(targets = "dev.tazer.offgrid.world.Cells", remap = false)
public class OffgridBccCellGuardFix {

    @Inject(method = "apply", at = @At("HEAD"), cancellable = true, remap = false)
    private static void mysticmonstrosityfixes$onlyEditLoadedCubes(
            Level level, BlockPos pos, UnaryOperator<Cell> change, boolean notify, int[] broken,
            CallbackInfoReturnable<Boolean> callback
    ) {
        if (!OffgridCubeCompat.isCubeLoaded(level, pos)) {
            callback.setReturnValue(false);
        }
    }
}
