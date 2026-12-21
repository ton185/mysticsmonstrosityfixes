package com.name.mysticmonstrosityfixes.mixin.tweaks;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Skips registration of CBMultipart Minecraft's part converters, while leaving its part
 * types (and their client renderers) registered so any existing multipart torches, levers
 * or buttons still load. Without the converters, new vanilla torch, soul/redstone torch,
 * lever and button placements stay ordinary vanilla blocks.
 */
@Mixin(targets = "codechicken.multipart.minecraft.MinecraftMultipartModContent", remap = false)
public abstract class DisableVanillaMultipartConversionsTweak {
    @Redirect(
            method = "init",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/registries/DeferredRegister;register(Lnet/minecraftforge/eventbus/api/IEventBus;)V",
                    ordinal = 1
            ),
            remap = false
    )
    private static void mysticmonstrosityfixes$skipVanillaPartConverters(DeferredRegister<?> register, IEventBus eventBus) {
        // The second register call is PART_CONVERTERS; the first (MULTIPART_TYPES) is left alone.
    }
}
