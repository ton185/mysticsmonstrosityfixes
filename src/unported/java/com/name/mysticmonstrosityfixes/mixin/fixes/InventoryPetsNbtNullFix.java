package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Inventory Pets reads a share-tag key that may be absent on items created by other mods or by an
 * older version of the mod. Return an empty compound tag instead of null so the caller cannot NPE.
 */
@Pseudo
@Mixin(targets = "com.inventorypets.pets.petChest", remap = false)
public class InventoryPetsNbtNullFix {
    @Redirect(at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;get(Ljava/lang/String;)Lnet/minecraft/nbt/Tag;"), method = "lambda$readShareTag$2", remap = false)
    private static Tag getNbtSafely(CompoundTag nbt, String key) {
        if (!nbt.contains(key)) {
            CompoundTag tag = new CompoundTag();
            nbt.put(key, tag);
        }
        return nbt.get(key);
    }
}
