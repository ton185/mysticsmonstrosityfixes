package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Blood Magic assumes every player has a Curios inventory. When Curios is present but the
 * inventory is empty or absent, return an empty list instead of dereferencing the missing
 * optional.
 */
@Pseudo
@Mixin(targets = "wayoftime.bloodmagic.compat.CuriosCompat", remap = false)
public class BloodMagicNullCapabilityFix {
    @Inject(at = @At("HEAD"), method = "getCuriosInventory", cancellable = true, remap = false)
    public void nullFix(Player player, CallbackInfoReturnable<NonNullList<ItemStack>> cir) {
        if (!hasCuriosInventory(player)) {
            cir.setReturnValue(NonNullList.create());
            cir.cancel();
        }
    }

    private static boolean hasCuriosInventory(Player player) {
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Method lookup = api.getMethod("getCuriosInventory", Player.class);
            Object result = lookup.invoke(null, player);
            return result instanceof Optional<?> optional && optional.isPresent();
        } catch (Throwable ignored) {
            // If the API shape changed, leave the mod's own behavior alone.
            return true;
        }
    }
}
