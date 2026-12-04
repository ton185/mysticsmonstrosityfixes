package com.name.mysticmonstrosityfixes.mixin.fixes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Capsule's recall enchantment scans inventories on every world tick and is a known lag source.
 * Cancelling its tick handler keeps the enchantment data intact but stops the scan.
 */
@Pseudo
@Mixin(targets = "capsule.enchantments.RecallEnchant", remap = false)
public class CapsuleDisableRecallEnchantment {

    @Inject(method = "onWorldTickEvent", at = @At("HEAD"), cancellable = true, remap = false)
    private static void mysticmonstrosityfixes$disableRecallTick(CallbackInfo callback) {
        callback.cancel();
    }
}
