package com.name.mysticmonstrosityfixes.mixin.fixes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import java.lang.reflect.Method;

/**
 * Krypton Reforged hard-codes a three-byte VarInt limit. Packet Fixer's configured limit may be
 * larger, so use its value when that mod is present and keep the vanilla-compatible default
 * otherwise.
 */
@Pseudo
@Mixin(targets = "me.steinborn.krypton.mod.shared.network.VarintByteDecoder", remap = false)
public abstract class KryptonReforgedVarIntFix {
    @ModifyConstant(method = "process", constant = @Constant(intValue = 3), remap = false)
    public int newSize(int original) {
        try {
            Class<?> config = Class.forName("dev.tonimatas.packetfixer.util.Config");
            Method getter = config.getMethod("getVarInt21Size");
            return (int) getter.invoke(null);
        } catch (Throwable ignored) {
            return original;
        }
    }
}
