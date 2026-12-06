package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.fallingcloud.bettercubicchunks.chunk.EmptyCubeSection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Repurposed Structures' {@code AirProcessor}, {@code CloseOffAirSourcesProcessor} and
 * {@code CloseOffFluidSourcesProcessor} fetch a chunk section and write into it directly instead of
 * calling {@link ChunkAccess#setBlockState}. In a cubic dimension that can hit Better Cubic
 * Chunks' {@link EmptyCubeSection} sentinel for a cube that has not been loaded yet, and the
 * sentinel deliberately throws.
 * <p>
 * Route only those sentinel writes through the chunk. BCC's chunk implementations materialize a
 * section that belongs to the current cube and drop writes outside the writable cube window, which
 * is what its normal structure/template writes already do. Materialized sections keep the direct
 * write path so this stays out of the hot path. If a future Repurposed Structures build moves the
 * write, the injection is skipped instead of failing class transformation.
 */
@Pseudo
@Mixin(
        targets = {
                "com.telepathicgrunt.repurposedstructures.world.processors.AirProcessor",
                "com.telepathicgrunt.repurposedstructures.world.processors.CloseOffAirSourcesProcessor",
                "com.telepathicgrunt.repurposedstructures.world.processors.CloseOffFluidSourcesProcessor"
        },
        remap = false
)
public class RepurposedStructuresCubicSectionWriteFix {

    @WrapOperation(
            method = "processBlock",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;"
            ),
            require = 0,
            remap = false
    )
    private static BlockState mysticmonstrosityfixes$writeThroughChunk(
            LevelChunkSection section,
            int localX, int localY, int localZ,
            BlockState state, boolean useLocks,
            Operation<BlockState> original,
            @Local(name = "currentChunk") ChunkAccess chunk,
            @Local(name = "sectionYIndex") int sectionYIndex
    ) {
        if (section instanceof EmptyCubeSection) {
            BlockPos pos = new BlockPos(
                    chunk.getPos().getMinBlockX() + localX,
                    chunk.getMinBuildHeight() + (sectionYIndex << 4) + localY,
                    chunk.getPos().getMinBlockZ() + localZ
            );
            return chunk.setBlockState(pos, state, false);
        }
        return original.call(section, localX, localY, localZ, state, useLocks);
    }
}
