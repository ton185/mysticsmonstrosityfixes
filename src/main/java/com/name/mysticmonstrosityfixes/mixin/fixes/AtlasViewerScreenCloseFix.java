package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.atlasviewer.AtlasMipLevels;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xfacthd.atlasviewer.client.screen.AtlasScreen;
import xfacthd.atlasviewer.client.screen.SpriteInfoScreen;

/**
 * AtlasViewer's screens inherit {@link Screen#removed()} instead of overriding it, so a mixin on
 * the screen class cannot inject into the close path. Release the generated atlas mips from the
 * vanilla screen hook instead, and leave every other screen untouched.
 */
@Mixin(Screen.class)
public class AtlasViewerScreenCloseFix {
    @Inject(method = "removed", at = @At("HEAD"))
    private void mmf$releaseAtlasMips(CallbackInfo ci) {
        if ((Object) this instanceof AtlasScreen) {
            AtlasMipLevels.onViewerClosed();
        } else if ((Object) this instanceof SpriteInfoScreen) {
            AtlasMipLevels.onScreenClosed(this);
        }
    }
}
