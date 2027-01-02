package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.mixincompat.SpiralAbyssMarrelicsHealthCompat;
import com.name.mysticmonstrosityfixes.mixincompat.SpiralAbyssMarrelicsHealthRuntime;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Combined redirect for the health-value clamp shared by Spiral Abyss and MAR Relics. Each mod's
 * own redirect is detached at startup by {@link SpiralAbyssMarrelicsHealthCompat}; this bridge
 * applies both range checks so wave health scaling and shackle health scaling both work.
 */
@Mixin(value = AttributeInstance.class, priority = 1_000_000)
public abstract class SpiralAbyssMarrelicsHealthFix {

    @Redirect(
            method = "calculateValue",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/attributes/Attribute;sanitizeValue(D)D"
            ),
            require = 0,
            expect = 0
    )
    private double mysticmonstrosityfixes$combineHealthRange(Attribute attribute, double value) {
        double sanitized = attribute.sanitizeValue(value);
        if (attribute == Attributes.MAX_HEALTH) {
            return SpiralAbyssMarrelicsHealthRuntime.extendedHealthValue(
                    (AttributeInstance) (Object) this, sanitized, value);
        }
        return sanitized;
    }
}
