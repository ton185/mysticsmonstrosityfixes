package com.name.mysticmonstrosityfixes.compat;

import com.mojang.logging.LogUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Terralith, TerraFusion and similar worldgen mods replace the {@code minecraft:overworld} noise
 * settings. Better Cubic Chunks generates the same world through its own
 * {@code bettercubicchunks:cubic_overworld} settings, so those mods' biomes appear through the
 * overworld biome preset but their terrain shape and biome surface rules never reach the cubic
 * generator.
 * <p>
 * This splice takes the active overworld router and surface rule and uses them for the normal
 * surface band (the overworld's own minY..maxY range, minus the five-block bedrock gradient).
 * BCC's router and surface rule still own the cavern, underdeep and sky bands, so the layered
 * preset keeps its extended range and sky islands. The settings holder is left untouched so BCC's
 * generation band lookup still sees {@code bettercubicchunks:cubic_overworld} and
 * {@code bettercubicchunks:cubic_default}.
 */
public final class BetterCubicChunksWorldgenSplice {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation CUBIC_OVERWORLD =
            ResourceLocation.fromNamespaceAndPath("bettercubicchunks", "cubic_overworld");
    private static final ResourceLocation CUBIC_DEFAULT =
            ResourceLocation.fromNamespaceAndPath("bettercubicchunks", "cubic_default");
    private static final ResourceKey<DensityFunction> Y_FUNCTION =
            ResourceKey.create(Registries.DENSITY_FUNCTION, ResourceLocation.withDefaultNamespace("y"));
    private static final String OPT_OUT = "mysticmonstrosityfixes.keepCubicOverworldNoise";
    private static final Map<Holder<NoiseGeneratorSettings>, NoiseGeneratorSettings> CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile RegistryAccess registryAccess;
    private static boolean announced;

    private BetterCubicChunksWorldgenSplice() {
    }

    public static void setRegistryAccess(RegistryAccess access) {
        registryAccess = access;
        CACHE.clear();
    }

    public static NoiseGeneratorSettings get(Holder<NoiseGeneratorSettings> holder) {
        NoiseGeneratorSettings original = holder.value();
        if (Boolean.getBoolean(OPT_OUT) || !isCubicSettings(holder)) {
            return original;
        }
        RegistryAccess access = registryAccess;
        if (access == null) {
            return original;
        }
        return CACHE.computeIfAbsent(holder, ignored -> splice(original, access));
    }

    private static boolean isCubicSettings(Holder<NoiseGeneratorSettings> holder) {
        return holder.unwrapKey()
                .map(key -> key.location().equals(CUBIC_OVERWORLD) || key.location().equals(CUBIC_DEFAULT))
                .orElse(false);
    }

    /**
     * TerraFusion only adapts a surface rule when its generator settings already know the
     * dimension type. The normal overworld settings are never attached to a level stem in a cubic
     * preset, so give that settings object the overworld dimension type before reading its rule.
     */
    private static void adaptTerraFusionOverworld(NoiseGeneratorSettings overworld, RegistryAccess access) {
        try {
            Method setter = overworld.getClass().getMethod(
                    "sethexabiomeultimatefusionDimensionTypeReference", Holder.class
            );
            Holder<DimensionType> overworldType = access.lookupOrThrow(Registries.DIMENSION_TYPE)
                    .getOrThrow(BuiltinDimensionTypes.OVERWORLD);
            setter.invoke(overworld, overworldType);
        } catch (NoSuchMethodException ignored) {
            // TerraFusion is not installed.
        } catch (ReflectiveOperationException | RuntimeException exception) {
            LOGGER.debug("Could not adapt TerraFusion surface rules for the cubic overworld", exception);
        }
    }

    private static NoiseGeneratorSettings splice(NoiseGeneratorSettings cubic, RegistryAccess access) {
        Holder<NoiseGeneratorSettings> overworldHolder =
                access.lookupOrThrow(Registries.NOISE_SETTINGS).get(NoiseGeneratorSettings.OVERWORLD).orElse(null);
        if (overworldHolder == null) {
            return cubic;
        }
        NoiseGeneratorSettings overworld = overworldHolder.value();
        if (overworld == cubic) {
            return cubic;
        }
        adaptTerraFusionOverworld(overworld, access);

        int minY = overworld.noiseSettings().minY();
        int height = overworld.noiseSettings().height();
        // The five-block gradient in the vanilla surface rule is bedrock. Starting above it keeps
        // the bedrock at the bottom of the real world from being repeated inside the cubic column.
        int surfaceMin = minY + 5;
        int surfaceMax = minY + height;
        if (height <= 5) {
            return cubic;
        }

        DensityFunction y = access.lookupOrThrow(Registries.DENSITY_FUNCTION)
                .getOrThrow(Y_FUNCTION)
                .value();
        NoiseRouter base = cubic.noiseRouter();
        NoiseRouter overworldRouter = overworld.noiseRouter();
        DensityFunction finalDensity = DensityFunctions.rangeChoice(
                y,
                surfaceMin,
                surfaceMax,
                overworldRouter.finalDensity(),
                base.finalDensity()
        );
        DensityFunction initialDensity = DensityFunctions.rangeChoice(
                y,
                surfaceMin,
                surfaceMax,
                overworldRouter.initialDensityWithoutJaggedness(),
                base.initialDensityWithoutJaggedness()
        );
        NoiseRouter splicedRouter = new NoiseRouter(
                base.barrierNoise(),
                base.fluidLevelFloodednessNoise(),
                base.fluidLevelSpreadNoise(),
                base.lavaNoise(),
                base.temperature(),
                base.vegetation(),
                base.continents(),
                base.erosion(),
                base.depth(),
                base.ridges(),
                initialDensity,
                finalDensity,
                base.veinToggle(),
                base.veinRidged(),
                base.veinGap()
        );

        SurfaceRules.RuleSource surfaceBand = SurfaceRules.ifTrue(
                SurfaceRules.yBlockCheck(VerticalAnchor.absolute(surfaceMin), 0),
                SurfaceRules.ifTrue(
                        SurfaceRules.not(SurfaceRules.yBlockCheck(VerticalAnchor.absolute(surfaceMax), 0)),
                        overworld.surfaceRule()
                )
        );
        SurfaceRules.RuleSource splicedSurface = SurfaceRules.sequence(surfaceBand, cubic.surfaceRule());

        if (!announced) {
            announced = true;
            LOGGER.info(
                    "Spliced minecraft:overworld terrain and surface rules into the cubic overworld settings for Y {}..{}; the cubic cavern, underdeep and sky bands keep BCC's rules",
                    surfaceMin, surfaceMax
            );
        }
        return new NoiseGeneratorSettings(
                cubic.noiseSettings(),
                cubic.defaultBlock(),
                cubic.defaultFluid(),
                splicedRouter,
                splicedSurface,
                cubic.spawnTarget(),
                cubic.seaLevel(),
                cubic.disableMobGeneration(),
                cubic.isAquifersEnabled(),
                cubic.oreVeinsEnabled(),
                cubic.useLegacyRandomSource()
        );
    }
}
