package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Solar Craft builds a shader during renderer construction, where the window may still be zero
 * sized. Use the real framebuffer size instead of the screen size so the shader has valid
 * dimensions on startup and while the window is minimized.
 */
@Pseudo
@Mixin(targets = "com.finderfeed.solarcraft.content.blocks.render.RuneEnergyPylonRenderer", remap = false)
public class SolarCraftShaderLoadCrashFix {
    @Redirect(at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getScreenWidth()I"), method = "loadShader", remap = false)
    public int fixWidth(Window instance) {
        return instance.getWidth();
    }

    @Redirect(at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getScreenHeight()I"), method = "loadShader", remap = false)
    public int fixHeight(Window instance) {
        return instance.getHeight();
    }
}
