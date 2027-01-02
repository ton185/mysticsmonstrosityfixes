package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Applies our Mixin config to {@link GameRenderer} so the config plugin can run the
 * post-application FastEvents holder repair on the fully merged class. Without a Mixin in this
 * config for the target, other mods' handlers on the class never reach our plugin.
 */
@Mixin(GameRenderer.class)
public abstract class FastEventsHolderCollisionFix {
    @Unique
    private static void fasteventsHolderCollisionMarker() {
    }
}
