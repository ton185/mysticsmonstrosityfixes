package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.cubic.StructureWindow;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Moog's Structure Lib checks whether a structure footprint lands in liquid by building a full
 * noise column and walking down from the top. With Better Cubic Chunks' bounded structure window
 * that is still a 32-block-wide, 640-block-tall column per footprint sample. The only value the
 * check needs is the topmost non-air block, which the heightmap already finds by scanning down and
 * stopping at the first hit. Build a small column around that block instead.
 */
@Pseudo
@Mixin(targets = "com.finndog.moogs_structures.world.structures.GenericJigsawStructure", remap = false)
public class MoogsStructureLiquidScanFix {

    private static final int MYSTIC_MIN_CUBIC_HEIGHT = 2048;

    @Inject(method = "isColumnInLiquid", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void mysticmonstrosityfixes$fastLiquidCheck(
            Structure.GenerationContext context, int x, int z,
            CallbackInfoReturnable<Boolean> callback
    ) {
        LevelHeightAccessor height = context.heightAccessor();
        if (!(context.chunkGenerator() instanceof NoiseBasedChunkGenerator)
                || (height.getHeight() <= MYSTIC_MIN_CUBIC_HEIGHT && !(height instanceof StructureWindow))) {
            return;
        }

        int surface = context.chunkGenerator().getFirstOccupiedHeight(
                x, z, Heightmap.Types.WORLD_SURFACE_WG, height, context.randomState());
        if (surface < height.getMinBuildHeight()) {
            callback.setReturnValue(false);
            return;
        }

        int minY = Math.floorDiv(
                Math.max(height.getMinBuildHeight(), surface - 1), 16) * 16;
        int maxY = Math.min(height.getMaxBuildHeight(),
                ((surface + 16 + 15) >> 4) << 4);
        if (surface < minY || surface >= maxY) {
            return;
        }

        NoiseColumn column = context.chunkGenerator().getBaseColumn(
                x, z, new StructureWindow(minY, maxY - minY), context.randomState());
        BlockState top = column.getBlock(surface);
        callback.setReturnValue(!top.getFluidState().isEmpty());
    }
}
