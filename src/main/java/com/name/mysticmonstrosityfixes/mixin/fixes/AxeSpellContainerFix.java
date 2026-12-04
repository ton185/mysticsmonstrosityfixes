package com.name.mysticmonstrosityfixes.mixin.fixes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skip BielGG's eager axe spell container setup. Axes keep their original NBT instead of gaining
 * an empty Iron's Spellbooks container on every scan.
 */
@Pseudo
@Mixin(targets = "com.example.chaotic_world_content.spells.AxeSpellContainerEvents", remap = false)
public final class AxeSpellContainerFix {
    @Inject(method = "ensureSlot", at = @At("HEAD"), cancellable = true, remap = false)
    private static void mysticmonstrosityfixes$skipEagerSlot(CallbackInfo callback) {
        callback.cancel();
    }

    @Inject(method = "initializeExistingAxes", at = @At("HEAD"), cancellable = true, remap = false)
    private static void mysticmonstrosityfixes$skipInventoryScan(CallbackInfo callback) {
        callback.cancel();
    }
}
