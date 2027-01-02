package com.name.mysticmonstrosityfixes.placeable;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

/**
 * Calls Placeable without a compile dependency. The lookup is deferred until a block actually
 * checks placement, which is after mods have finished constructing.
 * <p>
 * Placeable 1.2.x changed the floor-check methods to take the plant state. Older builds use the
 * two- and three-argument overloads, so each call site goes through the matching signatures.
 */
public final class PlaceableBridge {
    private static final int UNKNOWN = 0;
    private static final int ABSENT = 1;
    private static final int LEGACY = 2;
    private static final int MODERN = 3;

    private static volatile int mode = UNKNOWN;
    private static MethodHandle shouldSkip;
    private static MethodHandle additionalPlant;
    private static MethodHandle legacyValidFloor;
    private static MethodHandle legacyValidFloorState;
    private static MethodHandle validFloor;
    private static MethodHandle validFloorState;
    private static MethodHandle saplingCanGrow;
    private static MethodHandle saplingChecking;
    private static MethodHandle azaleaDependsOnAdditionalPlacement;

    private PlaceableBridge() {
    }

    public static boolean loaded() {
        resolve();
        return mode != UNKNOWN && mode != ABSENT;
    }

    public static boolean shouldSkip(BlockState state, BlockGetter level) {
        try {
            return (boolean) shouldSkip.invokeExact(state, level);
        } catch (Throwable thrown) {
            throw new IllegalStateException("Placeable.shouldSkipExpandedPlacement failed", thrown);
        }
    }

    /**
     * Does the plant have a valid floor in modern (1.2.x) builds, or any floor in older builds?
     */
    public static boolean isValidFloor(BlockState plant, LevelReader level, BlockPos pos) {
        try {
            if (mode == MODERN) {
                return (boolean) validFloor.invokeExact(plant, level, pos);
            }
            return (boolean) legacyValidFloor.invokeExact(level, pos);
        } catch (Throwable thrown) {
            throw new IllegalStateException("Placeable.isValidFloor failed", thrown);
        }
    }

    public static boolean isValidFloor(BlockState plant, BlockState floor, BlockGetter level, BlockPos pos) {
        try {
            if (mode == MODERN) {
                return (boolean) validFloorState.invokeExact(plant, floor, level, pos);
            }
            return (boolean) legacyValidFloorState.invokeExact(floor, level, pos);
        } catch (Throwable thrown) {
            throw new IllegalStateException("Placeable.isValidFloor failed", thrown);
        }
    }

    public static boolean isAdditionalPlant(BlockState state) {
        try {
            return (boolean) additionalPlant.invokeExact(state);
        } catch (Throwable thrown) {
            throw new IllegalStateException("PlaceableConfig.isAdditionalPlaceablePlant failed", thrown);
        }
    }

    /**
     * Placeable 1.2.1+ asks the sapling whether it can still survive without the expanded floor
     * rule. Its 1.2.0 and older builds instead checked the vanilla dirt and farmland floors.
     */
    public static boolean canGrowSapling(BlockState plant, LevelReader level, BlockPos pos) {
        if (mode == MODERN && saplingCanGrow != null) {
            try {
                return (boolean) saplingCanGrow.invokeExact(plant, level, pos);
            } catch (Throwable thrown) {
                throw new IllegalStateException("SaplingGrowthSupport.canGrow failed", thrown);
            }
        }
        BlockState floor = level.getBlockState(pos.below());
        return floor.is(BlockTags.DIRT) || floor.is(Blocks.FARMLAND);
    }

    /**
     * Returns true while Placeable is testing a sapling's vanilla survival, so the expanded
     * placement rule must not answer that test.
     */
    public static boolean isSaplingGrowthCheck(BlockState plant) {
        if (mode != MODERN || saplingChecking == null) {
            return false;
        }
        try {
            return (boolean) saplingChecking.invokeExact(plant);
        } catch (Throwable thrown) {
            throw new IllegalStateException("SaplingGrowthSupport.isCheckingSupport failed", thrown);
        }
    }

    /**
     * Returns true when azalea bonemeal would grow a tree that survives only because of
     * Placeable's additional block placements (1.2.2+).
     */
    public static boolean isAzaleaGrowthOnAdditionalPlacement(BlockState plant, LevelReader level, BlockPos pos) {
        if (mode != MODERN || azaleaDependsOnAdditionalPlacement == null) {
            return false;
        }
        try {
            return (boolean) azaleaDependsOnAdditionalPlacement.invokeExact(plant, level, pos);
        } catch (Throwable thrown) {
            throw new IllegalStateException("AzaleaGrowthSupport.dependsOnAdditionalPlacement failed", thrown);
        }
    }

    private static void resolve() {
        if (mode != UNKNOWN) {
            return;
        }
        synchronized (PlaceableBridge.class) {
            if (mode != UNKNOWN) {
                return;
            }
            Class<?> placeable;
            Class<?> config;
            try {
                placeable = Class.forName("it.bisumto.placeable.Placeable");
                config = Class.forName("it.bisumto.placeable.PlaceableConfig");
            } catch (ReflectiveOperationException | LinkageError absent) {
                mode = ABSENT;
                return;
            }
            try {
                MethodHandle skip = handle(placeable, "shouldSkipExpandedPlacement", BlockState.class, BlockGetter.class);
                MethodHandle plant = handle(config, "isAdditionalPlaceablePlant", BlockState.class);
                MethodHandle modernFloor = optionalFloor(placeable, BlockState.class, LevelReader.class, BlockPos.class);
                MethodHandle modernFloorState = optionalFloor(placeable,
                        BlockState.class, BlockState.class, BlockGetter.class, BlockPos.class);
                if (modernFloor != null && modernFloorState != null) {
                    shouldSkip = skip;
                    additionalPlant = plant;
                    validFloor = modernFloor;
                    validFloorState = modernFloorState;
                    saplingCanGrow = optionalHandle("it.bisumto.placeable.SaplingGrowthSupport",
                            "canGrow", BlockState.class, LevelReader.class, BlockPos.class);
                    saplingChecking = optionalHandle("it.bisumto.placeable.SaplingGrowthSupport",
                            "isCheckingSupport", BlockState.class);
                    azaleaDependsOnAdditionalPlacement = optionalHandle("it.bisumto.placeable.AzaleaGrowthSupport",
                            "dependsOnAdditionalPlacement", BlockState.class, LevelReader.class, BlockPos.class);
                    mode = MODERN;
                    return;
                }
                MethodHandle oldFloor = handle(placeable, "isValidFloor", LevelReader.class, BlockPos.class);
                MethodHandle oldFloorState = handle(placeable, "isValidFloor",
                        BlockState.class, BlockGetter.class, BlockPos.class);
                shouldSkip = skip;
                additionalPlant = plant;
                legacyValidFloor = oldFloor;
                legacyValidFloorState = oldFloorState;
                mode = LEGACY;
            } catch (ReflectiveOperationException | LinkageError incompatible) {
                mode = ABSENT;
            }
        }
    }

    private static MethodHandle optionalFloor(Class<?> owner, Class<?>... parameters) {
        try {
            return handle(owner, "isValidFloor", parameters);
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            return null;
        }
    }

    private static MethodHandle optionalHandle(String ownerName, String name, Class<?>... parameters) {
        try {
            return handle(Class.forName(ownerName), name, parameters);
        } catch (ReflectiveOperationException | LinkageError absent) {
            return null;
        }
    }

    private static MethodHandle handle(Class<?> owner, String name, Class<?>... parameters)
            throws ReflectiveOperationException {
        Method method = owner.getMethod(name, parameters);
        return MethodHandles.publicLookup().unreflect(method);
    }
}
