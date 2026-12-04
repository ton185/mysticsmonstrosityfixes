package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.fallingcloud.bettercubicchunks.worldgen.LayeredBiomeSource;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.levelgen.DensityFunctions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The layered Cubic preset samples the vanilla overworld multi-noise preset with the cubic
 * generator's own depth function. That function is an absolute Y gradient, so at a surface column
 * (around Y 64) it reads as "underground" and the preset picks cave/ocean parameters instead of
 * normal surface land. The surface layer is a normal overworld biome layer, so sample it with
 * depth zero, which is what the vanilla preset expects at the surface. Continentalness still
 * decides land versus ocean, and the cavern/sky layers keep their own explicit biomes.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.worldgen.LayeredBiomeSource", remap = false)
public class BetterCubicChunksSurfaceBiomeFix {

    /**
     * Biome sampling is one of the hottest paths in generation. The zero-depth sampler only
     * depends on the incoming sampler, so build it once per sampler instead of allocating a
     * Climate.Sampler record for every biome lookup.
     */
    private static final Map<Climate.Sampler, Climate.Sampler> ZERO_DEPTH =
            Collections.synchronizedMap(new WeakHashMap<>());

    @Inject(method = "getNoiseBiome", at = @At("HEAD"), cancellable = true, remap = false)
    private void mysticmonstrosityfixes$sampleSurfaceAtZeroDepth(
            int x, int y, int z, Climate.Sampler sampler, CallbackInfoReturnable<Holder<Biome>> callback
    ) {
        LayeredBiomeSource self = (LayeredBiomeSource) (Object) this;
        LayeredBiomeSource.Layer layer = self.layerFor(QuartPos.toBlock(y));
        if (!(layer.source() instanceof MultiNoiseBiomeSource)) {
            return;
        }
        // Only the layer that contains the normal surface (sea level 63). The cavern layer ends at
        // -320 and the sky layer starts at 2048, so they are left alone.
        if (layer.minY() > 63 || layer.maxY() <= 63) {
            return;
        }
        Climate.Sampler surfaceSampler = ZERO_DEPTH.computeIfAbsent(sampler, source -> new Climate.Sampler(
                source.temperature(),
                source.humidity(),
                source.continentalness(),
                source.erosion(),
                DensityFunctions.zero(),
                source.weirdness(),
                source.spawnTarget()
        ));
        callback.setReturnValue(layer.source().getNoiseBiome(x, y, z, surfaceSampler));
    }
}
