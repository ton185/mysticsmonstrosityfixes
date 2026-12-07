package com.name.mysticmonstrosityfixes.mixin.fixes;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Immersive Engineering's {@code blockstate} loot condition reads
 * {@code lootContext.getLevel().getBlockState(origin)}. Its global
 * {@code trial_vault_blueprint} modifier runs that condition for every loot table, including equipment
 * generated while a structure spawns an entity.
 * <p>
 * Blacksmith's parallel feature workers decorate a proto chunk off the server thread. If the loot
 * origin is in that still-generating chunk, the condition asks {@code ServerLevel} for the block,
 * which queues a chunk request on the server thread and waits for it. The server thread is already
 * waiting for the same decoration future, so neither side can finish; a thread dump shows the
 * worker in {@code ServerChunkCache.getChunk -> CompletableFuture.join} and the server thread in
 * {@code managedBlock -> waitForTasks}.
 * <p>
 * The condition only ever checks for a vault, and vault loot is generated later, on the server
 * thread, from a fully loaded chunk. During worldgen the block is either not available yet or the
 * read would force a chunk load, so fail the condition instead of touching the level. Keep the
 * original read for the normal server-thread case.
 */
@Pseudo
@Mixin(targets = "blusunrize.immersiveengineering.common.util.loot.LootBlockStateFromLocationPredicate", remap = false)
public class ImmersiveEngineeringLootBlockStateFix {

    @Inject(method = "test", at = @At("HEAD"), cancellable = true, remap = false)
    private void mysticmonstrosityfixes$skipUnsafeBlockStateRead(
            LootContext context, CallbackInfoReturnable<Boolean> callback
    ) {
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null) {
            return;
        }
        BlockPos pos = BlockPos.containing(origin);
        ServerLevel level = context.getLevel();
        if (!level.getServer().isSameThread() || !level.isLoaded(pos)) {
            callback.setReturnValue(false);
        }
    }
}
