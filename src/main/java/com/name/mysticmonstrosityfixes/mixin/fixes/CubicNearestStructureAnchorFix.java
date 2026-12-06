package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Pair;
import com.name.mysticmonstrosityfixes.cubic.CubicStructureSearchAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code /locate structure}, Explorer's Compass and mods such as Tombstone call
 * {@link ChunkGenerator#findNearestMapStructure}. In a cubic dimension that method runs the full
 * structure-presence check for every candidate chunk, and each check may call a structure's
 * {@code findGenerationPoint}. Without a vertical anchor, that generation point asks the chunk
 * generator for the surface of the whole cubic band.
 * <p>
 * The search already has a natural vertical anchor: the block position it was asked to search
 * around. Publish that Y for the duration of the search so structure generation only looks in the
 * player's vertical neighbourhood.
 */
@Mixin(ChunkGenerator.class)
public class CubicNearestStructureAnchorFix {

    private static final int MYSTIC_MAX_CUBIC_SEARCH_RADIUS =
            Math.max(1, Integer.getInteger("mysticmonstrosityfixes.cubicStructureSearchRadius", 16));

    @ModifyVariable(
            method = "findNearestMapStructure",
            at = @At("HEAD"),
            argsOnly = true,
            index = 4
    )
    private static int mysticmonstrosityfixes$capCubicSearchRadius(
            int searchRadius, @Local(argsOnly = true) ServerLevel level
    ) {
        return level.getHeight() > 2048 ? Math.min(searchRadius, MYSTIC_MAX_CUBIC_SEARCH_RADIUS) : searchRadius;
    }

    @Inject(method = "findNearestMapStructure", at = @At("HEAD"))
    private void mysticmonstrosityfixes$setNearestY(
            ServerLevel level, HolderSet<Structure> structures, BlockPos pos, int searchRadius,
            boolean skipKnownStructures,
            CallbackInfoReturnable<Pair<BlockPos, Holder<Structure>>> callback
    ) {
        CubicStructureSearchAnchor.setNearestY(pos.getY());
    }

    @Inject(method = "findNearestMapStructure", at = @At("RETURN"))
    private void mysticmonstrosityfixes$clearNearestY(
            ServerLevel level, HolderSet<Structure> structures, BlockPos pos, int searchRadius,
            boolean skipKnownStructures,
            CallbackInfoReturnable<Pair<BlockPos, Holder<Structure>>> callback
    ) {
        CubicStructureSearchAnchor.clear();
    }
}
