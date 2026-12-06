package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.llamalad7.mixinextras.sugar.Local;
import com.name.mysticmonstrosityfixes.cubic.StructureWindow;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Valhelsia's spawner-room providers build a full noise column and then walk only the range
 * between their configured minimum and the surface. In a cubic world that column is the structure
 * window (or, without the window fix, the whole band), so most of the generated column is never
 * read. Build the column around the range the provider is about to scan instead.
 * <p>
 * Both providers implement the same minY/maxY/sample shape; the vanilla and BCC presence is
 * checked by the mixin plugin. A provider whose configured range falls outside the bounded
 * structure window keeps the original column.
 */
@Pseudo
@Mixin(targets = {
        "com.stal111.valhelsia_structures.common.world.structures.height.SpawnerRoomHeightProvider",
        "com.stal111.valhelsia_structures.common.world.structures.height.DeepSpawnerRoomHeightProvider"
}, remap = false)
public abstract class ValhelsiaHeightScanFix {

    private static final int MYSTIC_MIN_CUBIC_HEIGHT = 2048;
    private static final Map<Class<?>, Method[]> MYSTIC_HEIGHT_METHODS = new ConcurrentHashMap<>();

    @Redirect(
            method = "sample",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/ChunkGenerator;getBaseColumn(IILnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/levelgen/RandomState;)Lnet/minecraft/world/level/NoiseColumn;"
            ),
            require = 0,
            remap = false
    )
    private NoiseColumn mysticmonstrosityfixes$boundedColumn(
            ChunkGenerator generator, int x, int z, LevelHeightAccessor height, RandomState random,
            @Local(argsOnly = true) BlockPos pos,
            @Local(argsOnly = true) Structure.GenerationContext context
    ) {
        if (!(generator instanceof NoiseBasedChunkGenerator)
                || (height.getHeight() <= MYSTIC_MIN_CUBIC_HEIGHT && !(height instanceof StructureWindow))) {
            return generator.getBaseColumn(x, z, height, random);
        }

        int min;
        int max;
        try {
            Method[] methods = MYSTIC_HEIGHT_METHODS.computeIfAbsent(
                    this.getClass(), type -> new Method[]{
                            mysticmonstrosityfixes$method(type, "minY"),
                            mysticmonstrosityfixes$method(type, "maxY")
                    });
            min = (Integer) methods[0].invoke(this, pos, context, Heightmap.Types.WORLD_SURFACE);
            max = (Integer) methods[1].invoke(this, pos, context, Heightmap.Types.WORLD_SURFACE);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return generator.getBaseColumn(x, z, height, random);
        }
        if (max <= min) {
            return generator.getBaseColumn(x, z, height, random);
        }

        int minY = Math.floorDiv(
                Math.max(height.getMinBuildHeight(), min - 16), 16) * 16;
        int maxY = Math.min(height.getMaxBuildHeight(),
                ((max + 16 + 15) >> 4) << 4);
        if (min < minY || max >= maxY) {
            return generator.getBaseColumn(x, z, height, random);
        }
        return generator.getBaseColumn(x, z, new StructureWindow(minY, maxY - minY), random);
    }

    private static Method mysticmonstrosityfixes$method(Class<?> type, String name) {
        try {
            return type.getMethod(name, BlockPos.class, Structure.GenerationContext.class, Heightmap.Types.class);
        } catch (NoSuchMethodException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
