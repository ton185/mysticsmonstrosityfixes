package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * FTB Essentials' /rtp probes every random candidate with {@code Level.getChunkAt} followed by
 * {@code Level.getHeightmapPos}. The chunk load forces full chunk generation, including structure
 * starts, features and lighting, for candidates that are usually thrown away again. In this pack a
 * single chunk costs several seconds, and the command can try dozens of candidates; a 71-attempt
 * /rtp was measured taking almost eight minutes, with the server thread waiting on a chunk worker.
 * <p>
 * The probe only needs the terrain surface. Ask the chunk generator for the base height of that
 * noise column instead, which does not create a chunk. The destination chunk is still generated
 * once by the teleport itself, so the player still gets a real chunk. If the candidate chunk is
 * already loaded, keep the normal heightmap path because it is cheap and includes features.
 * <p>
 * Better Cubic Chunks normally narrows {@code getBaseHeight} to its active generation band through
 * its band metadata, so a cubic column is not scanned across the full 32768-block dimension. If
 * that metadata is absent, the generator would expose the full cubic height; bound the probe
 * around sea level so a missing datapack cannot turn one candidate into a full-height scan.
 */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbessentials.commands.groups.TeleportingCommands", remap = false)
public class FTBEssentialsRtpProbeFix {

    @Redirect(
            method = "findBlockPos",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getChunkAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/chunk/LevelChunk;"
            ),
            require = 0,
            remap = false
    )
    private static LevelChunk mysticmonstrosityfixes$skipProbeChunkLoad(ServerLevel level, BlockPos pos) {
        // The return value is popped by findBlockPos. Do not generate a chunk just to read a height.
        return null;
    }

    @Redirect(
            method = "findBlockPos",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;getHeightmapPos(Lnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"
            ),
            require = 0,
            remap = false
    )
    private static BlockPos mysticmonstrosityfixes$probeHeightWithoutChunk(
            ServerLevel level, Heightmap.Types type, BlockPos pos
    ) {
        if (level.hasChunkAt(pos)) {
            return level.getHeightmapPos(type, pos);
        }
        try {
            ChunkGenerator generator = level.getChunkSource().getGenerator();
            LevelHeightAccessor probeLevel = mysticmonstrosityfixes$probeHeightAccessor(level, generator);
            int height = generator.getBaseHeight(
                    pos.getX(), pos.getZ(), type, probeLevel, level.getChunkSource().randomState());
            return pos.atY(height);
        } catch (RuntimeException exception) {
            // A custom generator may not support base-height queries. Fall back to the original
            // chunk-based lookup rather than guessing; this is the slow path we are avoiding.
            level.getChunkAt(pos);
            return level.getHeightmapPos(type, pos);
        }
    }

    private static LevelHeightAccessor mysticmonstrosityfixes$probeHeightAccessor(
            ServerLevel level, ChunkGenerator generator
    ) {
        int generatorDepth = generator.getGenDepth();
        // Better Cubic Chunks replaces the generator's full cubic depth with the active band
        // height. If its band metadata is missing, the generator still reports the full 32768+
        // block depth; cap that scan to the surface range around sea level instead of letting
        // getBaseHeight walk the whole cubic dimension.
        if (generatorDepth <= 8192) {
            return level;
        }
        int minY = Math.max(generator.getMinY(), level.getSeaLevel() - 2048);
        int maxY = Math.min(generator.getMinY() + generatorDepth, level.getSeaLevel() + 4096);
        return maxY > minY ? new ProbeHeightAccessor(minY, maxY - minY) : level;
    }

    private record ProbeHeightAccessor(int minY, int height) implements LevelHeightAccessor {
        @Override
        public int getMinBuildHeight() {
            return this.minY;
        }

        @Override
        public int getHeight() {
            return this.height;
        }
    }
}
