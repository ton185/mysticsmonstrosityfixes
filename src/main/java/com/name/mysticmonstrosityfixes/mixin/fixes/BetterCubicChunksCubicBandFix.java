package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.mojang.logging.LogUtils;
import dev.fallingcloud.bettercubicchunks.worldgen.GeneratorBands;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Better Cubic Chunks 0.1.9 ships the layered Cubic preset with a generation band that only covers
 * Y -320..2367. Its own biome layers describe an underdeep, a magma sea, caverns and sky islands
 * far outside that band, and its noise settings are built for the full -16384..3584 range. As a
 * result none of the layered preset's custom biomes get terrain, and the sky islands at about
 * Y 2700 never generate at all.
 * <p>
 * The shipped band also leaves {@code lava_floor_height} at zero, which would fill the whole deep
 * range with the default fluid. Use the full dimension range and put the lava floor at Y -2560,
 * matching the {@code magma_depths} layer and the configured deep-lava band.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.worldgen.GeneratorBands", remap = false)
public class BetterCubicChunksCubicBandFix {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation CUBIC_OVERWORLD = ResourceLocation.fromNamespaceAndPath("bettercubicchunks", "cubic_overworld");
    private static final int UNDERDEEP_MIN_Y = -16384;
    private static final int SKY_TOP_Y = 3584;
    private static final int MAGMA_TOP_Y = -2560;

    @Inject(method = "load", at = @At("RETURN"), remap = false)
    private static void mysticmonstrosityfixes$extendCubicBand(ResourceManager manager, CallbackInfo callback) {
        try {
            Field field = GeneratorBands.class.getDeclaredField("bands");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<ResourceLocation, GeneratorBands.Band> current =
                    (Map<ResourceLocation, GeneratorBands.Band>) field.get(null);
            GeneratorBands.Band old = current.get(CUBIC_OVERWORLD);
            if (old == null) {
                return;
            }
            // Only replace the known broken 0.1.7-0.1.9 values. A later release that fixes its
            // own layout keeps its values.
            if (old.minY() != -320 || old.height() != 2688 || old.lavaFloorHeight() != 0) {
                return;
            }
            Map<ResourceLocation, GeneratorBands.Band> fixed = new HashMap<>(current);
            fixed.put(CUBIC_OVERWORLD, new GeneratorBands.Band(
                    UNDERDEEP_MIN_Y,
                    SKY_TOP_Y - UNDERDEEP_MIN_Y,
                    MAGMA_TOP_Y - UNDERDEEP_MIN_Y,
                    old.deepLavaMinY(),
                    old.deepLavaMaxY(),
                    old.lodSkyMinY(),
                    old.lodSkyMaxY(),
                    old.airAboveY()
            ));
            field.set(null, Map.copyOf(fixed));
            LOGGER.info("Extended Better Cubic Chunks' cubic_overworld band to Y {}..{} so its deep, cavern and sky biomes generate",
                    UNDERDEEP_MIN_Y, SKY_TOP_Y);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            LOGGER.warn("Could not extend Better Cubic Chunks' cubic_overworld generation band", exception);
        }
    }
}
