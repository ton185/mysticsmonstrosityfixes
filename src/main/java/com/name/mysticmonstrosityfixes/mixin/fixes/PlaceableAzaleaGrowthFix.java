package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.placeable.PlaceableBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AzaleaBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Placeable 1.2.2 adds a required {@code performBonemeal} inject to {@link AzaleaBlock} using
 * its official method name. The other Placeable fixes supply a decoy for their targets; this
 * does the same for azalea and applies Placeable's decorative-growth rule to the real method.
 */
@Mixin(AzaleaBlock.class)
public class PlaceableAzaleaGrowthFix {
    @SuppressWarnings("unused")
    @Unique
    private void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
    }

    @Inject(method = "performBonemeal", at = @At("HEAD"), cancellable = true)
    private void mysticmonstrosityfixes$keepDecorative(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, CallbackInfo ci) {
        if (!PlaceableBridge.loaded()) {
            return;
        }
        if (PlaceableBridge.isAzaleaGrowthOnAdditionalPlacement(state, level, pos)) {
            ci.cancel();
        }
    }
}
