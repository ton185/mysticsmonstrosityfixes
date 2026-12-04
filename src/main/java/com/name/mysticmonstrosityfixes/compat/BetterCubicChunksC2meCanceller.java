package com.name.mysticmonstrosityfixes.compat;

import com.bawnorton.mixinsquared.api.MixinCanceller;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Better Cubic Chunks and C2ME both replace the vanilla chunk scheduler. C2ME's rewritten chunk
 * system owns {@code ChunkHolder} statuses, tickets and chunk unload decisions, while BCC generates
 * cube statuses from the same holders through a separate worker pool. The combination can leave
 * cubes waiting on columns that C2ME has already retired, which is seen as teleporting into a
 * frozen world or flying into cubes that never arrive until the server is restarted.
 * <p>
 * MixinSquared is bundled by C2ME. When both mods are installed this canceller leaves C2ME's
 * density-function compiler, aquifer and worldgen optimizations enabled (BCC explicitly supports
 * those) but drops the chunk-system rewrite, notickvd, scheduling, chunk I/O and threaded-lighting
 * mixins so the vanilla column scheduler BCC expects stays in place.
 * <p>
 * Point {@code -Dmysticmonstrosityfixes.keepC2MEChunkSystem=true} at the JVM to opt out.
 */
public final class BetterCubicChunksC2meCanceller implements MixinCanceller {
    private static final Logger LOGGER = LoggerFactory.getLogger("Mystic Monstrosity Fixes");
    private static final String OPT_OUT = "mysticmonstrosityfixes.keepC2MEChunkSystem";
    private static final String[] CANCELLED_PREFIXES = {
            "com.ishland.c2me.rewrites.chunksystem.",
            "com.ishland.c2me.notickvd.",
            "com.ishland.c2me.opts.scheduling.",
            "com.ishland.c2me.fixes.general.threading_issues.",
            "com.ishland.c2me.rewrites.chunkio.",
            "com.ishland.c2me.threading.lighting."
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
                            "Better Cubic Chunks is installed: C2ME's chunk-system rewrite is disabled so cube streaming and teleports use the scheduler BCC was built for"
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
                && BetterCubicChunksC2meCanceller.class.getClassLoader().getResource(
                "dev/fallingcloud/bettercubicchunks/BetterCubicChunks.class") != null;
        active = enabled;
        return enabled;
    }
}
