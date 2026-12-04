package com.name.mysticmonstrosityfixes.mixin.fixes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.lang.reflect.Method;

/**
 * Journey Into the Light checks for updates during login. A failed network lookup throws instead
 * of reporting "offline", which crashes the client on a flaky or absent connection.
 */
@Pseudo
@Mixin(targets = "net.jitl.client.ClientLoginChecker", remap = false)
public class JITLOfflineCrashFix {
    @Redirect(method = "onPlayerLogin", at = @At(value = "INVOKE", target = "Lnet/jitl/core/helper/InternetHandler;isOnline()Z"), remap = false)
    private static boolean isOnlineNoThrow() {
        return online();
    }

    @Redirect(method = "onPlayerLogin", at = @At(value = "INVOKE", target = "Lnet/jitl/core/helper/InternetHandler;isUpdateAvailable()Z"), remap = false)
    private static boolean isUpdateAvailableNoThrow() {
        return online();
    }

    private static boolean online() {
        try {
            Class<?> handler = Class.forName("net.jitl.core.helper.InternetHandler");
            Method isOnline = handler.getMethod("isOnline");
            return (boolean) isOnline.invoke(null);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
