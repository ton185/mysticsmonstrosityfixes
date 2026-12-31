package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntComparators;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps {@link StackedContents} recipe matching from crashing when a modded ingredient returns
 * {@code null} from {@link Ingredient#getStackingIds()} while claiming to be simple.
 * <p>
 * {@code ShapelessRecipe#matches} sends simple recipes through {@link StackedContents}, whose
 * {@code RecipePicker} copies every ingredient's stacking ids into an {@code IntCollection}. A
 * custom ingredient that breaks {@code getStackingIds()} by returning {@code null} therefore fails
 * inside {@code AbstractIntCollection.addAll}. Project Expansion's Arcane Transmutation Tablet
 * matches every crafting recipe against its grid, so one such recipe crashed the recipe lookup on
 * both the client and the integrated server.
 * <p>
 * Both calls in {@code RecipePicker} are wrapped: the one that collects the available item ids and
 * the one that later maps each ingredient to those ids. A null result is rebuilt from the
 * ingredient's own items, which is what the default {@code Ingredient#getStackingIds}
 * implementation does. If the ingredient cannot provide items, it contributes no ids and the
 * recipe simply does not match instead of taking down recipe lookup.
 * <p>
 * The first time a broken ingredient class is seen its name is logged once, because the stack trace
 * has already unwound past the ingredient by the time the null list is reported and the log is the
 * only way to tell which mod needs the fix.
 */
@Mixin(targets = "net.minecraft.world.entity.player.StackedContents$RecipePicker")
public abstract class RecipePickerNullIngredientFix {

    private static final Set<Class<?>> REPORTED_INGREDIENTS = ConcurrentHashMap.newKeySet();

    @Redirect(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/crafting/Ingredient;getStackingIds()Lit/unimi/dsi/fastutil/ints/IntList;"))
    private IntList mmf$getStackingIdsForRecipe(Ingredient ingredient) {

        return mmf$safeStackingIds(ingredient);
    }

    @Redirect(
            method = "getUniqueAvailableIngredientItems",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/crafting/Ingredient;getStackingIds()Lit/unimi/dsi/fastutil/ints/IntList;"))
    private IntList mmf$getStackingIdsForItems(Ingredient ingredient) {

        return mmf$safeStackingIds(ingredient);
    }

    private static IntList mmf$safeStackingIds(Ingredient ingredient) {

        IntList ids = ingredient.getStackingIds();
        if (ids != null) {
            return ids;
        }

        if (REPORTED_INGREDIENTS.add(ingredient.getClass())) {
            LogUtils.getLogger().warn(
                    "Mystic's Monstrosity Fixes: ingredient {} returned a null stacking-id list; rebuilding it from its items",
                    ingredient.getClass().getName());
        }

        ItemStack[] items = ingredient.getItems();
        if (items == null) {
            return IntLists.EMPTY_LIST;
        }

        IntArrayList fallback = new IntArrayList(items.length);
        for (ItemStack item : items) {
            if (item != null) {
                fallback.add(StackedContents.getStackingIndex(item));
            }
        }
        fallback.sort(IntComparators.NATURAL_COMPARATOR);
        return fallback;
    }
}
