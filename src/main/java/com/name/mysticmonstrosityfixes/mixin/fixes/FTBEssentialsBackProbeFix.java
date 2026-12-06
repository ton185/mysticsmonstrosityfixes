package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * FTB Essentials' {@code /back} first searches a 33x33 spiral around the saved position for a
 * non-suffocating spot. Each candidate calls {@code ServerLevel.getBlockState}, and in a cubic
 * world the saved position is usually in an unloaded column, so the search generates a chunk for
 * every candidate before the teleport even starts. That is the same freeze as the old {@code /rtp}
 * probe. Unloaded candidates are treated as open air; the saved position itself is used, and the
 * single destination chunk is loaded by the teleport normally. Loaded chunks keep the original
 * safety check.
 */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbessentials.util.TeleportPos", remap = false)
public class FTBEssentialsBackProbeFix {

    @Redirect(
            method = "checkForPos",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"
            ),
            require = 0,
            remap = false
    )
    private static BlockState mysticmonstrosityfixes$skipUnloadedBackProbe(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return level.getBlockState(pos);
    }
}
