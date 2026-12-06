package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.cubic.StructureWindow;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.structures.NetherFossilStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Nether fossils sample a height and then walk a noise column only from that height down to the
 * lava sea. In a cubic Nether the column is still the whole structure window, so most of the
 * generated blocks are never read. Remember the sampled height and build the column only around
 * the range the fossil scan is about to walk. Normal-height dimensions are left alone.
 */
@Mixin(NetherFossilStructure.class)
public class NetherFossilColumnScanFix {

    private static final int MYSTIC_MIN_CUBIC_HEIGHT = 2048;
    private static final ThreadLocal<Integer> MYSTIC_SAMPLED_HEIGHT = new ThreadLocal<>();

    @Inject(method = "findGenerationPoint", at = @At("HEAD"))
    private void mysticmonstrosityfixes$clearHeight(
            net.minecraft.world.level.levelgen.structure.Structure.GenerationContext context,
            CallbackInfoReturnable<Optional<net.minecraft.world.level.levelgen.structure.Structure.GenerationStub>> callback
    ) {
        MYSTIC_SAMPLED_HEIGHT.remove();
    }

    @Redirect(
            method = "findGenerationPoint",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/heightproviders/HeightProvider;sample(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;)I"
            )
    )
    private static int mysticmonstrosityfixes$rememberHeight(
            HeightProvider provider, RandomSource random, WorldGenerationContext context
    ) {
        int sampled = provider.sample(random, context);
        MYSTIC_SAMPLED_HEIGHT.set(sampled);
        return sampled;
    }

    @Redirect(
            method = "findGenerationPoint",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBaseColumn(IILnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)Lnet/minecraft/world/level/NoiseColumn;"
            )
    )
    private static NoiseColumn mysticmonstrosityfixes$boundedFossilColumn(
            ChunkGenerator generator, int x, int z, LevelHeightAccessor height, RandomState random
    ) {
        Integer sampled = MYSTIC_SAMPLED_HEIGHT.get();
        MYSTIC_SAMPLED_HEIGHT.remove();
        if (sampled == null
                || !(generator instanceof NoiseBasedChunkGenerator)
                || (height.getHeight() <= MYSTIC_MIN_CUBIC_HEIGHT && !(height instanceof StructureWindow))) {
            return generator.getBaseColumn(x, z, height, random);
        }

        int seaLevel = generator.getSeaLevel();
        int low = Math.min(seaLevel, sampled);
        int high = Math.max(seaLevel, sampled);
        int minY = Math.floorDiv(
                Math.max(height.getMinBuildHeight(), low - 16), 16) * 16;
        int maxY = Math.min(height.getMaxBuildHeight(),
                ((high + 16 + 15) >> 4) << 4);
        if (sampled < minY || sampled >= maxY) {
            return generator.getBaseColumn(x, z, height, random);
        }
        return generator.getBaseColumn(x, z, new StructureWindow(minY, maxY - minY), random);
    }
}
