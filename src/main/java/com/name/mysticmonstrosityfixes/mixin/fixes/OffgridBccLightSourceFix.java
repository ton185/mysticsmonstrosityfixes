package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.offgrid.OffgridCubeCompat;
import dev.fallingcloud.bettercubicchunks.core.CubicDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.BiConsumer;

/**
 * Offgrid appends overlay light sources for every cell in a column. BCC only has some cubes of a
 * cubic column loaded, so filter those additions to cubes that have data and avoid queuing light
 * work at empty Y positions.
 */
@Mixin(ChunkAccess.class)
public class OffgridBccLightSourceFix {

    @ModifyVariable(method = "findBlockLightSources", at = @At("HEAD"), argsOnly = true)
    private BiConsumer<BlockPos, BlockState> mysticmonstrosityfixes$filterLightSources(
            BiConsumer<BlockPos, BlockState> output
    ) {
        if (!((Object) this instanceof LevelChunk chunk)) {
            return output;
        }
        Level level = chunk.getLevel();
        if (!CubicDimensions.isCubic(level)) {
            return output;
        }
        return (pos, state) -> {
            if (OffgridCubeCompat.hasCubeData(level, pos)) {
                output.accept(pos, state);
            }
        };
    }
}
