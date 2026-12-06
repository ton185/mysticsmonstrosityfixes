package com.name.mysticmonstrosityfixes.mixin.fixes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * BCC's surface sampler starts at the top of the generation band and walks down until it finds
 * solid density. The layered Cubic preset has sky islands around Y 2700 and a band top at Y 3584,
 * so normal ground below Y 320 costs dozens of density samples per probe. This cap keeps the
 * sampler in a normal-surface window; a dimension with terrain entirely above the cap reports no
 * ground instead of the wrong ground, which only means those cubes are loaded rather than held.
 * The window is deliberately wider than the vanilla overworld so mountains still work.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.worldgen.PreliminarySurface", remap = false)
public class BetterCubicChunksSurfaceScanCapFix {

    private static final int MYSTIC_SURFACE_SCAN_MIN_Y = -512;
    private static final int MYSTIC_SURFACE_SCAN_MAX_Y = 512;

    @ModifyVariable(method = "find", at = @At("HEAD"), argsOnly = true, index = 2, remap = false)
    private static int mysticmonstrosityfixes$capScanFloor(int minY) {
        return Math.max(minY, MYSTIC_SURFACE_SCAN_MIN_Y);
    }

    @ModifyVariable(method = "find", at = @At("HEAD"), argsOnly = true, index = 3, remap = false)
    private static int mysticmonstrosityfixes$capScanCeiling(int maxY) {
        return Math.min(maxY, MYSTIC_SURFACE_SCAN_MAX_Y);
    }
}
