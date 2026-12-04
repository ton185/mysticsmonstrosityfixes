package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.ftb.mods.ftblibrary.integration.JEIIntegration;
import mezz.jei.api.runtime.IJeiRuntime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * FTB Library asks JEI for the ingredient under the mouse even when the JEI runtime has not
 * initialized (for example while another screen is closing). Return no ingredient instead of
 * dereferencing the null runtime.
 */
@Mixin(value = JEIIntegration.class, remap = false)
public class FTBLibraryNullFix {
    @Shadow(remap = false)
    public static IJeiRuntime runtime;

    @Inject(method = "getClickableIngredientUnderMouse", at = @At("HEAD"), cancellable = true, remap = false)
    private void mysticmonstrosityfixes$nullCheck(double mouseX, double mouseY,
                                                  CallbackInfoReturnable<Optional<?>> cir) {
        if (runtime == null) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
