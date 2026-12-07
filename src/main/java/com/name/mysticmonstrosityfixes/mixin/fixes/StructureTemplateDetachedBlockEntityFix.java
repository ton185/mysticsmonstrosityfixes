package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Structure templates clear the block entity already at a destination position before placing a
 * block that carries NBT. During world generation that position is usually in a proto chunk, and a
 * block entity restored from the chunk's pending NBT by {@code WorldGenRegion#getBlockEntity} has no
 * level: {@code BlockEntity#loadStatic} cannot attach one.
 * <p>
 * Modded clear callbacks may assume the block entity is live. Create's smart fluid pipe clears its
 * filter through {@code FilteringBehaviour#setFilter}, whose callback reads
 * {@code level.isClientSide}, so an overlapping structure piece that replaces a pipe crashes feature
 * decoration with a null pointer exception. Create's track observer and roller filters have the
 * same assumption. The crash is more likely with parallel feature workers such as Blacksmith's,
 * which decorate more pieces around the same chunk, but the detached block entity itself is a
 * normal proto-chunk copy.
 * <p>
 * Skip the clear for a detached block entity. It is a transient copy of pending proto-chunk NBT,
 * not a live block entity, and the barrier and replacing block discard it immediately afterwards.
 * Attached block entities are still cleared as usual.
 */
@Mixin(StructureTemplate.class)
public class StructureTemplateDetachedBlockEntityFix {

    @WrapOperation(
            method = "placeInWorld",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/Clearable;tryClear(Ljava/lang/Object;)V"
            )
    )
    private static void mysticmonstrosityfixes$keepDetachedBlockEntity(
            Object blockEntity, Operation<Void> original
    ) {
        if (blockEntity instanceof BlockEntity detached && detached.getLevel() == null) {
            return;
        }
        original.call(blockEntity);
    }
}
