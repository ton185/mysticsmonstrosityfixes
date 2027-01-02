package com.name.mysticmonstrosityfixes.shutterup;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Calls ShutterUp without a compile dependency. The lookup is deferred until an entity picks a
 * block, which is after mods have finished constructing. A missing or changed helper leaves
 * vanilla picking in place.
 */
public final class ShutterUpBridge {
    private static volatile boolean resolved;
    private static MethodHandle clipOpenLeaves;

    private ShutterUpBridge() {
    }

    /**
     * Returns the block hit ShutterUp would pick through an open shutter, or null when ShutterUp's
     * helper is unavailable.
     */
    public static BlockHitResult clipOpenLeaves(BlockGetter level, Vec3 start, Vec3 end) {
        MethodHandle handle = handle();
        if (handle == null) {
            return null;
        }
        try {
            return (BlockHitResult) handle.invokeExact(level, start, end);
        } catch (Throwable thrown) {
            clipOpenLeaves = null;
            return null;
        }
    }

    private static MethodHandle handle() {
        if (!resolved) {
            synchronized (ShutterUpBridge.class) {
                if (!resolved) {
                    clipOpenLeaves = resolve();
                    resolved = true;
                }
            }
        }
        return clipOpenLeaves;
    }

    private static MethodHandle resolve() {
        try {
            Class<?> shutterBlock = Class.forName("com.evandev.shutterup.block.ShutterBlock");
            return MethodHandles.publicLookup().findStatic(shutterBlock, "clipOpenLeaves",
                    MethodType.methodType(BlockHitResult.class, BlockGetter.class, Vec3.class, Vec3.class));
        } catch (ReflectiveOperationException | LinkageError absent) {
            return null;
        }
    }
}
