package com.name.mysticmonstrosityfixes.mixin.fixes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "net.soulsweaponry.util.WeaponUtil", remap = false)
public class MixinSoulslikeWeaponryLoadCheck {
    @Shadow(remap = false)
    public static boolean isModLoaded(String modId) {
        throw new UnsupportedOperationException("Implemented via mixin");
    }

    @Unique
    private static boolean mysticmonstrosityfixes$isFightModLoaded = false;
    @Unique
    private static boolean mysticmonstrosityfixes$isFightModCached = false;

    /**
     * @author ton185
     * @reason Cache modLoad results
     */
    @Overwrite(remap = false)
    public static boolean isFightModLoaded() {
        if (mysticmonstrosityfixes$isFightModCached) return mysticmonstrosityfixes$isFightModLoaded;
        mysticmonstrosityfixes$isFightModCached = true;
        return mysticmonstrosityfixes$isFightModLoaded = isModLoaded("bettercombat") || isModLoaded("epicfight");
    }
}
