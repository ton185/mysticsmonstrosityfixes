package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Async mod ({@code harimt}) runs living-entity ticks on its {@code Async-Tick} worker pool.
 * Undergarden's infection tick sends a sync packet every 20 ticks, and its damage hook sends one
 * too, both from whichever thread is ticking the entity. The packet distributor then walks
 * {@code ChunkMap}'s tracking set and goes through Immersive Portals' redirect hook off the server
 * thread. Immersive Portals logs "It's possible that a mod is trying to handle packet in
 * networking thread instead of server thread", and the chunk map is read from a worker at the same
 * time the server thread can change its tracking set.
 * <p>
 * Queue the same send onto the server thread instead. The infection values were already written by
 * the worker tick, and the packet is rebuilt on the server thread, so the client still receives the
 * current values a moment later.
 */
@Pseudo
@Mixin(targets = "quek.undergarden.event.UthericInfectionEvents", remap = false)
public class UthericInfectionPacketThreadFix {

    @Shadow
    private static void sendInfectionSyncPacket(Entity entity) {
        throw new AssertionError();
    }

    @Inject(method = "sendInfectionSyncPacket", at = @At("HEAD"), cancellable = true, remap = false)
    private static void mysticmonstrosityfixes$sendOnServerThread(Entity entity, CallbackInfo callback) {
        MinecraftServer server = entity.getServer();
        if (server == null || server.isSameThread()) {
            return;
        }
        callback.cancel();
        server.execute(() -> sendInfectionSyncPacket(entity));
    }
}
