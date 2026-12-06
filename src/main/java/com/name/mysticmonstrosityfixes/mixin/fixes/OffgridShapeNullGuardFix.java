package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Offgrid's {@code getShape} and {@code getCollisionShape} return hooks call
 * {@code original.isEmpty()} without a null check. Some shape-cache rebuild paths (seen with
 * MoreCulling during a resource reload) pass null through the return chain, which makes Offgrid
 * throw {@code NullPointerException} in its hook. Run first and turn a null shape into
 * {@link Shapes#empty()}.
 * <p>
 * Priority is below Offgrid's default mixin priority so this return hook is inserted before
 * Offgrid's hook at the same RETURN point.
 */
@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 500)
public class OffgridShapeNullGuardFix {

    @ModifyReturnValue(
            method = "getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("RETURN")
    )
    private VoxelShape mysticmonstrosityfixes$guardShape(
            VoxelShape original, BlockGetter level, BlockPos pos, CollisionContext context
    ) {
        return original == null ? Shapes.empty() : original;
    }

    @ModifyReturnValue(
            method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("RETURN")
    )
    private VoxelShape mysticmonstrosityfixes$guardCollisionShape(
            VoxelShape original, BlockGetter level, BlockPos pos, CollisionContext context
    ) {
        return original == null ? Shapes.empty() : original;
    }
}
