package com.name.mysticmonstrosityfixes.offgrid;

import dev.fallingcloud.bettercubicchunks.core.CubePos;
import dev.fallingcloud.bettercubicchunks.core.CubeStatus;
import dev.fallingcloud.bettercubicchunks.core.CubicDimensions;
import dev.fallingcloud.bettercubicchunks.chunk.LoadedCubes;
import dev.fallingcloud.bettercubicchunks.server.CubicServerLevel;
import dev.fallingcloud.bettercubicchunks.server.ICubicServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;

/**
 * Offgrid stores its cells per column chunk. Better Cubic Chunks keeps a column around while
 * individual 16x16x16 cubes are loaded, unloaded and generated independently, so a column-level
 * {@code hasChunkAt} check is not enough. These helpers answer whether the cube containing a cell
 * is actually present.
 */
public final class OffgridCubeCompat {

    private static volatile Method clientCubeLoaded;

    private OffgridCubeCompat() {
    }

    public static boolean isCubeLoaded(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return level != null && level.hasChunkAt(pos);
        }
        if (!CubicDimensions.isCubic(serverLevel)) {
            return serverLevel.hasChunkAt(pos);
        }
        return LoadedCubes.isFull(serverLevel, pos);
    }

    public static boolean hasCubeData(ServerLevel level, BlockPos pos) {
        if (!CubicDimensions.isCubic(level)) {
            return level.hasChunkAt(pos);
        }
        CubicServerLevel cubic = ((ICubicServerLevel) level).bcc$cubic();
        if (cubic == null) {
            return level.hasChunkAt(pos);
        }
        CubeStatus status = cubic.statusOf(CubePos.ofBlock(pos.getX(), pos.getY(), pos.getZ()));
        return status != null && status.hasData();
    }

    /**
     * Light sources are collected on both sides. On the client, resolve BCC's client cube check
     * reflectively so this common helper does not force the client-only class onto dedicated
     * servers.
     */
    public static boolean hasCubeData(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            return hasCubeData(serverLevel, pos);
        }
        if (level == null) {
            return false;
        }
        if (!CubicDimensions.isCubic(level)) {
            return level.hasChunkAt(pos);
        }
        try {
            Method method = clientCubeLoaded;
            if (method == null) {
                method = Class.forName("dev.fallingcloud.bettercubicchunks.client.ClientCubes")
                        .getMethod("isCubeLoaded", Level.class, BlockPos.class);
                clientCubeLoaded = method;
            }
            return (Boolean) method.invoke(null, level, pos);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return level.hasChunkAt(pos);
        }
    }
}
