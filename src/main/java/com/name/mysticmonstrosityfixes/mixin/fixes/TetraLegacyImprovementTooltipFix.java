package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import se.mickelus.tetra.items.modular.IModularItem;

/**
 * Tetra 6.15 replaced {@code getImprovementTooltip(String, int, boolean)} with an overload that
 * also takes the item stack. TetraModify Core 6.9.x still calls the old signature from its
 * tooltip builder, so hovering a modular item throws {@link NoSuchMethodError}.
 * <p>
 * The old implementation passed {@code null} as the stack, so the compatibility method forwards
 * to the current overload with a null stack. The mixin plugin only applies this when the old
 * method is absent and the new overload is present.
 */
@Mixin(value = IModularItem.class, remap = false)
public interface TetraLegacyImprovementTooltipFix extends IModularItem {

    default String getImprovementTooltip(String improvementKey, int level, boolean canHone) {
        return getImprovementTooltip(improvementKey, level, (ItemStack) null, canHone);
    }
}
