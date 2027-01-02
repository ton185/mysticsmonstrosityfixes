package com.name.mysticmonstrosityfixes.mixincompat;

import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * Runtime half of the Spiral Abyss/MAR Relics health bridge. Loaded only from the bridge mixin's
 * handler so the target attribute classes are not resolved while Mixin is selecting configs.
 */
public final class SpiralAbyssMarrelicsHealthRuntime {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String WAVE_SCALING = "com.pla.spiral_abyss.encounter.WaveScaling";
    private static final String WAVE_SCALING_FIELD = "HEALTH_MODIFIER";
    /** MAR Relics stores this UUID on its shackle item rather than exposing it from a public API. */
    private static final UUID MARRELIC_SHACKLE_HEALTH = UUID.fromString("93947fb7-d653-4caf-ad94-c4564c2cd7cc");

    private static volatile boolean spiralModifierResolved;
    private static volatile UUID spiralHealthModifier;

    private SpiralAbyssMarrelicsHealthRuntime() {
    }

    /**
     * Applies both mods' max-health range rules to the vanilla-sanitized value. Spiral Abyss raises
     * wave-scaled health up to float range; MAR Relics lets a positive shackle modifier pass the raw
     * value through. Each rule keeps its own cap/behavior and the larger result wins.
     */
    public static double extendedHealthValue(AttributeInstance instance, double sanitized, double value) {
        double result = sanitized;
        if (instance == null || !Double.isFinite(value)) {
            return result;
        }
        UUID spiralModifier = spiralHealthModifier();
        if (value > 1024.0 && spiralModifier != null && instance.getModifier(spiralModifier) != null) {
            result = Math.max(result, Math.min((double) Float.MAX_VALUE, value));
        }
        if (value > sanitized) {
            AttributeModifier shackle = instance.getModifier(MARRELIC_SHACKLE_HEALTH);
            if (shackle != null && shackle.getAmount() > 0.0) {
                result = Math.max(result, value);
            }
        }
        return result;
    }

    private static UUID spiralHealthModifier() {
        if (spiralModifierResolved) {
            return spiralHealthModifier;
        }
        synchronized (SpiralAbyssMarrelicsHealthRuntime.class) {
            if (spiralModifierResolved) {
                return spiralHealthModifier;
            }
            try {
                Class<?> waveScaling = Class.forName(WAVE_SCALING);
                Field field = waveScaling.getField(WAVE_SCALING_FIELD);
                Object value = field.get(null);
                if (value instanceof UUID uuid) {
                    spiralHealthModifier = uuid;
                }
            } catch (ReflectiveOperationException | LinkageError | SecurityException exception) {
                LOGGER.debug("Could not read Spiral Abyss's health modifier UUID", exception);
            }
            spiralModifierResolved = true;
        }
        return spiralHealthModifier;
    }
}