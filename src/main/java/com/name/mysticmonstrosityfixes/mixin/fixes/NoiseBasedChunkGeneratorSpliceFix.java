package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.compat.BetterCubicChunksWorldgenSplice;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Feeds the spliced overworld router and surface rule to the generator entry points that consume
 * the whole {@link NoiseGeneratorSettings}. The settings holder itself stays the original BCC
 * holder, so the generation-band lookup still sees {@code bettercubicchunks:cubic_overworld}.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorSpliceFix {
    @Shadow
    @Final
    private Holder<NoiseGeneratorSettings> settings;

    @ModifyArg(
            method = "createNoiseChunk",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/NoiseChunk;forChunk(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/levelgen/DensityFunctions$BeardifierOrMarker;Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;Lnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;Lnet/minecraft/world/level/levelgen/blending/Blender;)Lnet/minecraft/world/level/levelgen/NoiseChunk;"
            ),
            index = 3
    )
    private NoiseGeneratorSettings mmf$spliceNoiseChunk(NoiseGeneratorSettings original) {
        return BetterCubicChunksWorldgenSplice.get(this.settings);
    }

    @ModifyArg(
            method = "iterateNoiseColumn",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/NoiseChunk;<init>(ILnet/minecraft/world/level/levelgen/RandomState;IILnet/minecraft/world/level/levelgen/NoiseSettings;Lnet/minecraft/world/level/levelgen/DensityFunctions$BeardifierOrMarker;Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;Lnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;Lnet/minecraft/world/level/levelgen/blending/Blender;)V"
            ),
            index = 6
    )
    private NoiseGeneratorSettings mmf$spliceHeightmapNoiseChunk(NoiseGeneratorSettings original) {
        return BetterCubicChunksWorldgenSplice.get(this.settings);
    }

    @Redirect(
            method = "buildSurface(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/levelgen/blending/Blender;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;surfaceRule()Lnet/minecraft/world/level/levelgen/SurfaceRules$RuleSource;"
            )
    )
    private SurfaceRules.RuleSource mmf$spliceSurfaceRule(NoiseGeneratorSettings settings) {
        return BetterCubicChunksWorldgenSplice.get(this.settings).surfaceRule();
    }

    @Redirect(
            method = "applyCarvers",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;surfaceRule()Lnet/minecraft/world/level/levelgen/SurfaceRules$RuleSource;"
            )
    )
    private SurfaceRules.RuleSource mmf$spliceCarverSurfaceRule(NoiseGeneratorSettings settings) {
        return BetterCubicChunksWorldgenSplice.get(this.settings).surfaceRule();
    }
}
