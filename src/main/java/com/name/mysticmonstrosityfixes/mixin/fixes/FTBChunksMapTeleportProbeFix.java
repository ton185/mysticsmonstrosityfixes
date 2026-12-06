package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * FTB Chunks' map teleport has the same probe as the old {@code /rtp} path: when the client does
 * not know the destination Y it calls {@code ServerLevel.getChunkAt} and reads the chunk heightmap,
 * which generates the whole destination chunk (structure starts, features and lighting) on the
 * server thread before the teleport starts. For an unloaded destination, read the noise-column
 * height instead and let the teleport load the chunk normally. A loaded chunk keeps the original
 * heightmap and water adjustment.
 */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbchunks.net.TeleportFromMapPacket", remap = false)
public class FTBChunksMapTeleportProbeFix {

    @Redirect(
            method = "lambda$handle$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getChunkAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/chunk/LevelChunk;"
            ),
            require = 0,
            remap = false
    )
    private static LevelChunk mysticmonstrosityfixes$skipMapChunkLoad(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) ? level.getChunkAt(pos) : null;
    }

    @Redirect(
            method = "lambda$handle$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/ChunkAccess;getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"
            ),
            require = 0,
            remap = false
    )
    private static int mysticmonstrosityfixes$mapProbeHeight(
            ChunkAccess chunk, Heightmap.Types type, int x, int z,
            @Local ServerLevel level
    ) {
        if (chunk != null) {
            return chunk.getHeight(type, x, z);
        }
        return level.getChunkSource().getGenerator().getBaseHeight(
                x, z, type, level, level.getChunkSource().randomState());
    }

    @Redirect(
            method = "lambda$handle$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/ChunkAccess;getMinBuildHeight()I"
            ),
            require = 0,
            remap = false
    )
    private static int mysticmonstrosityfixes$probeMinHeight(
            ChunkAccess chunk, @Local ServerLevel level
    ) {
        return chunk != null ? chunk.getMinBuildHeight() : level.getMinBuildHeight();
    }

    @WrapOperation(
            method = "lambda$handle$0",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/ftb/mods/ftbchunks/util/HeightUtils;getHeight(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos$MutableBlockPos;)I"
            ),
            require = 0,
            remap = false
    )
    private static int mysticmonstrosityfixes$skipWaterProbe(
            Level level, ChunkAccess chunk, BlockPos.MutableBlockPos pos,
            Operation<Integer> original
    ) {
        return chunk == null ? -32767 : original.call(level, chunk, pos);
    }
}
