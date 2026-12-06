package com.name.mysticmonstrosityfixes.offgrid.client;

import dev.fallingcloud.bettercubicchunks.client.ClientCubes;
import dev.fallingcloud.bettercubicchunks.core.CubicDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Client-side cube check for Offgrid overlays. BCC keeps column chunks on the client while
 * individual cubes arrive and leave, so a cell in the column is only visible when its cube is
 * present.
 */
public final class OffgridCubeCompatClient {

    private OffgridCubeCompatClient() {
    }

    public static boolean isCubeLoaded(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return false;
        }
        if (!CubicDimensions.isCubic(level)) {
            return level.hasChunkAt(pos);
        }
        return ClientCubes.isCubeLoaded(level, pos);
    }
}
