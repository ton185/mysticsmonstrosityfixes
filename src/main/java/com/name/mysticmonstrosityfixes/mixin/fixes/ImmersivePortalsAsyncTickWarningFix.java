package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.compat.AsyncTickThreads;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Immersive Portals warns whenever a packet is redirected from a thread other than the level's
 * server thread. The Async mod ({@code harimt}) deliberately ticks entities, runs natural spawning
 * and some tracking work on its {@code Async-Tick-Pool-Thread-*} workers, so every mod that sends a
 * tracking packet during that work trips the warning even though Immersive Portals' redirection is
 * thread-local and works on those threads.
 * <p>
 * One 19-minute server session logged 8,126 of these warnings, mostly Twilight Forest's
 * travellers-gear wing-state packet, plus relics, Goety, Amendments, Scholar and Async's own
 * spawning path. The warning is only a diagnostic; the redirect still runs on the calling thread.
 * Skip it for Async's tick pool and keep it for real networking threads, where it is still useful.
 */
@Pseudo
@Mixin(targets = "qouteall.imm_ptl.core.network.PacketRedirection", remap = false)
public class ImmersivePortalsAsyncTickWarningFix {

    @Redirect(
            method = "withForceRedirectAndGet",
            at = @At(
                    value = "INVOKE",
                    target = "Lorg/slf4j/Logger;error(Ljava/lang/String;Ljava/lang/Throwable;)V"
            ),
            remap = false
    )
    private static void mysticmonstrosityfixes$skipAsyncTickWarning(
            Logger logger, String message, Throwable throwable
    ) {
        if (!AsyncTickThreads.isAsyncTickThread(Thread.currentThread())) {
            logger.error(message, throwable);
        }
    }
}
