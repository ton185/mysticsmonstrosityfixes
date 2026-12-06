package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.fallingcloud.bettercubicchunks.config.BccConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A far teleport drops thousands of old cubes at once. BCC still asks the renderer to rebuild
 * every removed cube and its eight neighbours, even when those sections are already far outside
 * the player's view. Sodium happily queues all of those rebuild jobs, and the new view's cubes
 * then wait behind them, which is the long freeze before BCC's held-player message appears.
 * <p>
 * Remove the old cube from the client column as usual, but do not schedule a rebuild when the
 * cube is outside the current horizontal or vertical view. If a later teleport brings it back,
 * the incoming cube payload marks it dirty again.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.client.ClientCubeHandler", remap = false)
public class BetterCubicChunksUnloadRenderFix {

    private static final int MYSTIC_VIEW_MARGIN = 2;

    @Redirect(
            method = "dropRenderCopy",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;setSectionDirty(III)V"
            ),
            require = 0,
            remap = false
    )
    private static void mysticmonstrosityfixes$skipFarRenderCopy(
            LevelRenderer renderer, int cubeX, int cubeY, int cubeZ
    ) {
        if (!mysticmonstrosityfixes$farFromView(cubeX, cubeY, cubeZ)) {
            renderer.setSectionDirty(cubeX, cubeY, cubeZ);
        }
    }

    @Redirect(
            method = "lambda$handleCubeUnload$7",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientLevel;setSectionDirtyWithNeighbors(III)V"
            ),
            require = 0,
            remap = false
    )
    private static void mysticmonstrosityfixes$skipFarNeighbourRebuild(
            ClientLevel level, int cubeX, int cubeY, int cubeZ
    ) {
        if (!mysticmonstrosityfixes$farFromView(cubeX, cubeY, cubeZ)) {
            level.setSectionDirtyWithNeighbors(cubeX, cubeY, cubeZ);
        }
    }

    private static boolean mysticmonstrosityfixes$farFromView(int cubeX, int cubeY, int cubeZ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }
        int horizontal = minecraft.options.getEffectiveRenderDistance() + MYSTIC_VIEW_MARGIN;
        int vertical = BccConfig.get().verticalViewDistance() + MYSTIC_VIEW_MARGIN;
        int playerCubeY = Math.floorDiv(minecraft.player.getBlockY(), 16);
        return Math.abs(cubeX - minecraft.player.chunkPosition().x) > horizontal
                || Math.abs(cubeZ - minecraft.player.chunkPosition().z) > horizontal
                || Math.abs(cubeY - playerCubeY) > vertical;
    }
}
