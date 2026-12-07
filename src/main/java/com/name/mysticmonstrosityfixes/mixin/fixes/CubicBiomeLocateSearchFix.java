package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.util.Pair;
import com.name.mysticmonstrosityfixes.cubic.LocateBudgetExceeded;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Predicate;

/**
 * {@code /locate biome} uses {@link BiomeSource#findClosestBiome3d}. In a cubic level the vanilla
 * base implementation samples the entire Y -16384..3584 band for every column in a 6400-block
 * spiral: hundreds of millions of climate samples, all on the server thread. Biome-source wrappers
 * such as Lithostitched's injector inherit this base method, so the existing BCC-targeted radius
 * cap on {@code LayeredBiomeSource} never runs for them.
 * <p>
 * Cap the requested radius and give the cubic search a wall-clock budget. The budget is checked
 * inside the noise lookup and aborts with an empty result, which lets {@code /locate} report that
 * the biome was not found instead of freezing the server. Normal-height dimensions are untouched.
 */
@Mixin(BiomeSource.class)
public class CubicBiomeLocateSearchFix {

    private static final int MAX_CUBIC_BIOME_RADIUS = Math.max(32,
            Integer.getInteger("mysticmonstrosityfixes.cubicBiomeSearchRadius", 2048));
    private static final long BUDGET_NANOS = Math.max(50L,
            Long.getLong("mysticmonstrosityfixes.cubicBiomeLocateBudgetMs", 750L)) * 1_000_000L;
    private static final ThreadLocal<Long> MYSTIC_DEADLINE = new ThreadLocal<>();

    @ModifyVariable(
            method = "findClosestBiome3d",
            at = @At("HEAD"),
            argsOnly = true,
            index = 2
    )
    private int mysticmonstrosityfixes$capBiomeRadius(int radius) {
        return Math.min(radius, MAX_CUBIC_BIOME_RADIUS);
    }

    @WrapMethod(method = "findClosestBiome3d")
    private Pair<BlockPos, Holder<Biome>> mysticmonstrosityfixes$boundedBiomeSearch(
            BlockPos pos, int radius, int horizontalStep, int verticalStep,
            Predicate<Holder<Biome>> predicate, Climate.Sampler sampler, LevelReader level,
            Operation<Pair<BlockPos, Holder<Biome>>> original
    ) {
        if (level.getHeight() <= 2048) {
            return original.call(pos, radius, horizontalStep, verticalStep, predicate, sampler, level);
        }

        MYSTIC_DEADLINE.set(System.nanoTime() + BUDGET_NANOS);
        try {
            return original.call(pos, radius, horizontalStep, verticalStep, predicate, sampler, level);
        } catch (LocateBudgetExceeded exhausted) {
            return null;
        } finally {
            MYSTIC_DEADLINE.remove();
        }
    }

    @Redirect(
            method = "findClosestBiome3d",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/biome/BiomeSource;getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;"
            ),
            require = 0
    )
    private static Holder<Biome> mysticmonstrosityfixes$checkBiomeBudget(
            BiomeSource source, int x, int y, int z, Climate.Sampler sampler
    ) {
        Long deadline = MYSTIC_DEADLINE.get();
        if (deadline != null && System.nanoTime() > deadline) {
            throw new LocateBudgetExceeded();
        }
        return source.getNoiseBiome(x, y, z, sampler);
    }
}
