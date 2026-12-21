package com.name.mysticmonstrosityfixes.mixin.fixes;

import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.item.Scroll;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * ISS-Scroll-Description 1.0.0 injects at the head of {@code Scroll.appendHoverText} and calls
 * {@code ISpellContainer.get(itemStack).getSpellAtIndex(0)} without a null check. Display-only
 * scroll stacks without spell NBT, such as the stacks Completionist's Index creates for its item
 * listing, make {@code get} return null and crash while the tooltip is being built.
 * <p>
 * This mixin runs first (lower priority values are applied first) and cancels the tooltip when
 * there is no spell container. Iron's own formatter already returns no lines for those stacks,
 * so the resulting tooltip is unchanged.
 */
@Mixin(value = Scroll.class, priority = 500, remap = false)
public abstract class ScrollDescriptionNullContainerFix {
    @Inject(
            method = "m_7373_(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Ljava/util/List;Lnet/minecraft/world/item/TooltipFlag;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void mysticmonstrosityfixes$skipTooltipWithoutSpellContainer(
            ItemStack itemStack,
            Level context,
            List<Component> lines,
            TooltipFlag flag,
            CallbackInfo callback
    ) {
        if (ISpellContainer.get(itemStack) == null) {
            callback.cancel();
        }
    }
}
