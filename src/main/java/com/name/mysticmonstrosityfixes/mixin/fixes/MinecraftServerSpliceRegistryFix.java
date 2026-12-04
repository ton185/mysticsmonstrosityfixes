package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.compat.BetterCubicChunksWorldgenSplice;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures the server's frozen registries before it creates the level stems. The splice needs the
 * active {@code minecraft:overworld} noise settings, which are only available from that registry
 * access, and chunk generation starts after {@code createLevels}.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerSpliceRegistryFix {
    @Inject(method = "createLevels", at = @At("HEAD"))
    private void mmf$captureWorldgenRegistries(ChunkProgressListener listener, CallbackInfo callback) {
        BetterCubicChunksWorldgenSplice.setRegistryAccess(((MinecraftServer) (Object) this).registryAccess());
    }
}
