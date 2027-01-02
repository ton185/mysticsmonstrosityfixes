package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.binaris.wizardry.api.content.util.RegistryUtils;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Breaks recursive enchantability checks between EBWizardry's item capability listener and
 * items whose default-stack construction or max-stack lookup gathers capabilities again.
 * EBWizardry's listener calls {@code isSafelyEnchantable(Item)}, which asks the item for its
 * default stack and then checks that stack's enchantability. Avaritia Integration's SlashBlade
 * item builds its blade state while creating that default stack, and Occultism's
 * FamiliarRingItem reads its bound spirit while resolving its max stack size. Either path can
 * fire capability gathering and the listener again, which overflows the stack before
 * EBWizardry's exception handling can see it.
 * <p>
 * A normal lookup still returns the item's real default stack and performs the real check. Only
 * when the same item is already being built on the current thread does the default-stack
 * redirect return the empty stack. Only when the same item's enchantability check is already in
 * progress on the current thread does the self-call redirect return {@code false}. Both guards
 * are removed in {@code finally} blocks, and no item type is special-cased.
 */
@Mixin(RegistryUtils.class)
public abstract class WizardryEnchantabilityRecursionFix {
    @Unique
    private static final ThreadLocal<Set<Item>> mysticmonstrosityfixes$buildingItems = new ThreadLocal<>();
    @Unique
    private static final ThreadLocal<Set<Item>> mysticmonstrosityfixes$checkingItems = new ThreadLocal<>();

    @Redirect(
            method = "isSafelyEnchantable(Lnet/minecraft/world/item/Item;)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/Item;getDefaultInstance()Lnet/minecraft/world/item/ItemStack;"
            ),
            require = 0,
            expect = 0
    )
    private static ItemStack mysticmonstrosityfixes$defaultInstance(Item item) {
        Set<Item> building = mysticmonstrosityfixes$getBuildingItems();
        if (!building.add(item)) {
            return ItemStack.EMPTY;
        }
        try {
            return item.getDefaultInstance();
        } finally {
            building.remove(item);
        }
    }

    @Redirect(
            method = "isSafelyEnchantable(Lnet/minecraft/world/item/Item;)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/binaris/wizardry/api/content/util/RegistryUtils;isSafelyEnchantable(Lnet/minecraft/world/item/ItemStack;)Z"
            ),
            require = 0,
            expect = 0,
            remap = false
    )
    private static boolean mysticmonstrosityfixes$checkEnchantable(ItemStack stack) {
        Item item = stack.getItem();
        Set<Item> checking = mysticmonstrosityfixes$getCheckingItems();
        if (!checking.add(item)) {
            return false;
        }
        try {
            return RegistryUtils.isSafelyEnchantable(stack);
        } finally {
            checking.remove(item);
        }
    }

    @Unique
    private static Set<Item> mysticmonstrosityfixes$getBuildingItems() {
        Set<Item> building = mysticmonstrosityfixes$buildingItems.get();
        if (building == null) {
            building = Collections.newSetFromMap(new IdentityHashMap<>());
            mysticmonstrosityfixes$buildingItems.set(building);
        }
        return building;
    }

    @Unique
    private static Set<Item> mysticmonstrosityfixes$getCheckingItems() {
        Set<Item> checking = mysticmonstrosityfixes$checkingItems.get();
        if (checking == null) {
            checking = Collections.newSetFromMap(new IdentityHashMap<>());
            mysticmonstrosityfixes$checkingItems.set(checking);
        }
        return checking;
    }
}
