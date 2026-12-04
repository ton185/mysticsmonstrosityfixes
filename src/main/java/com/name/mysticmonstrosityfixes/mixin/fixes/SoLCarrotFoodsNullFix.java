package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Pseudo
@Mixin(targets = "com.cazsius.solcarrot.client.FoodItems", remap = false)
public class SoLCarrotFoodsNullFix {
    @Shadow(remap = false)
    private static List<Item> foodsBeforeBlacklist;

    @Inject(at = @At("HEAD"), method = "applyBlacklist", remap = false)
    private static void nullCheck(CallbackInfo ci) {
        if (foodsBeforeBlacklist == null) {
            List<Item> foods = new ArrayList<>();
            for (Item item : BuiltInRegistries.ITEM) {
                if (item.components().has(DataComponents.FOOD)) {
                    foods.add(item);
                }
            }
            foods.sort(Comparator.comparing(food -> I18n.get(food.getDescriptionId() + ".name", new Object[0])));
            foodsBeforeBlacklist = foods;
        }
    }
}
