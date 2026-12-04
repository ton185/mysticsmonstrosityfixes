package com.name.mysticmonstrosityfixes.compat;

import com.bawnorton.mixinsquared.api.MixinCanceller;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * ModernFix's worldgen allocation, climate-column and surface-rule caches assume a vanilla column
 * is generated once and then decorated. Better Cubic Chunks builds a {@code NoiseChunk} for every
 * cube and reuses the column's density functions across the whole vertical range, so those caches
 * turn each cube into a large, repeatedly rebuilt structure. In a cubic world they raise terrain
 * generation from a few milliseconds per cube to multiple seconds per cube, which leaves sky and
 * cavern cubes pending long enough that players see the biomes but no terrain.
 * <p>
 * MixinSquared is bundled by C2ME. When both ModernFix and BCC are installed this canceller
 * disables only ModernFix's worldgen allocation group; the rest of ModernFix stays active.
 * <p>
 * Point {@code -Dmysticmonstrosityfixes.keepModernFixWorldgenAllocation=true} at the JVM to opt out.
 */
public final class BetterCubicChunksModernFixCanceller implements MixinCanceller {
    private static final Logger LOGGER = LoggerFactory.getLogger("Mystic Monstrosity Fixes");
    private static final String OPT_OUT = "mysticmonstrosityfixes.keepModernFixWorldgenAllocation";
    private static final String[] CANCELLED_PREFIXES = {
            "org.embeddedt.modernfix.common.mixin.perf.worldgen_allocation.",
            "org.embeddedt.modernfix.common.mixin.perf.climate_column_cache.",
            "org.embeddedt.modernfix.common.mixin.perf.optimize_surface_rules."
    };
    private static Boolean active;
    private static boolean announced;

    @Override
    public boolean shouldCancel(List<String> targetClassNames, String mixinClassName) {
        if (mixinClassName == null || !isActive()) {
            return false;
        }
        for (String prefix : CANCELLED_PREFIXES) {
            if (mixinClassName.startsWith(prefix)) {
                if (!announced) {
                    announced = true;
                    LOGGER.info(
                            "Better Cubic Chunks is installed: ModernFix's worldgen allocation, climate-column and surface-rule caches are disabled because they make cube generation take seconds instead of milliseconds"
                    );
                }
                return true;
            }
        }
        return false;
    }

    private static boolean isActive() {
        Boolean known = active;
        if (known != null) {
            return known;
        }
        boolean enabled = !Boolean.getBoolean(OPT_OUT)
                && BetterCubicChunksModernFixCanceller.class.getClassLoader().getResource(
                "dev/fallingcloud/bettercubicchunks/BetterCubicChunks.class") != null;
        active = enabled;
        return enabled;
    }
}
