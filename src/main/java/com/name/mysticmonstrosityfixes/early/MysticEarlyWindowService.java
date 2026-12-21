package com.name.mysticmonstrosityfixes.early;

import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Early ModLauncher guard for Drippy Loading Screen running alongside Slothfullllll.
 * <p>
 * Slothfullllll installs a {@code ModuleClassLoader} hook that pumps Forge's early display
 * whenever a class is loaded on the main thread. Drippy's early-window takeover calls GLFW on
 * the main thread for the first time; that class load triggers the pump while the main thread has
 * no current OpenGL context. Slothfullllll then renders Forge's early window from the main thread,
 * and the JVM aborts in {@code glBindFramebuffer}.
 * <p>
 * This service runs before Drippy's transformation service initialises and replaces
 * Slothfullllll's pump with a wrapper that skips pumping only while a Drippy early-window frame is
 * on the stack. Both early loading screens stay enabled; normal pumping resumes as soon as the
 * takeover call returns.
 */
public final class MysticEarlyWindowService implements ITransformationService, BooleanSupplier {
    private static final Logger LOGGER = LogManager.getLogger("mysticmonstrosityfixes");
    private static final String MODULE_CLASS_LOADER = "cpw.mods.cl.ModuleClassLoader";
    /**
     * Slothfullllll relocates its {@code ModuleLoaderHook} into the package of
     * {@code ModuleClassLoader} and arms the relocated copy. The original copy in
     * {@code com.misanthropy.slothfullllll.boot} is never used by the class-loader hook.
     */
    private static final String SLOTHFUL_HOOK_CLASS =
            "cpw.mods.cl.SlothfullllllModuleLoaderHook";
    private static final String DRIPPY_EARLY_PACKAGE =
            "de.keksuccino.drippyloadingscreen.earlywindow.";

    private BooleanSupplier pump;
    private boolean active;
    private boolean loggedSkip;

    @Override
    public String name() {
        return "mysticmonstrosityfixes_early";
    }

    @Override
    public void onLoad(IEnvironment environment, Set<String> otherServices) {
        installGuard();
    }

    @Override
    public void initialize(IEnvironment environment) {
        installGuard();
    }

    @Override
    public List<ITransformer> transformers() {
        return List.of();
    }

    private synchronized void installGuard() {
        if (active || !isDrippyPresent()) {
            return;
        }
        try {
            Class<?> hostClass = findClass(MODULE_CLASS_LOADER);
            if (hostClass == null) {
                return;
            }
            Class<?> hookClass = Class.forName(SLOTHFUL_HOOK_CLASS, false, hostClass.getClassLoader());
            Field pumpField = hookClass.getField("pump");
            Object current = pumpField.get(null);
            if (!(current instanceof BooleanSupplier supplier) || current == this) {
                return;
            }
            pump = supplier;
            pumpField.set(null, this);
            active = true;
            LOGGER.info("Guarding Slothfullllll's early-window pump during Drippy's early-window takeover");
        } catch (ClassNotFoundException | LinkageError ignored) {
            // Either mod is absent, or Slothfullllll did not install its class-loader hook.
        } catch (Throwable throwable) {
            LOGGER.warn("Could not install the Drippy early-window pump guard", throwable);
        }
    }

    private static boolean isDrippyPresent() {
        ModuleLayer layer = MysticEarlyWindowService.class.getModule().getLayer();
        if (layer == null) {
            return false;
        }
        for (Module module : layer.modules()) {
            if (module.getName().startsWith("de.keksuccino.drippyloadingscreen")) {
                return true;
            }
        }
        return false;
    }

    private static Class<?> findClass(String className) {
        ClassLoader[] loaders = {
                MysticEarlyWindowService.class.getClassLoader(),
                Thread.currentThread().getContextClassLoader(),
                ClassLoader.getSystemClassLoader()
        };
        for (ClassLoader loader : loaders) {
            if (loader == null) {
                continue;
            }
            try {
                return Class.forName(className, false, loader);
            } catch (ClassNotFoundException ignored) {
            }
        }
        return null;
    }

    @Override
    public boolean getAsBoolean() {
        if (isInsideDrippyEarlyWindow()) {
            if (!loggedSkip) {
                loggedSkip = true;
                LOGGER.info("Skipped Slothfullllll's early-window pump during Drippy's early-window takeover");
            }
            return true;
        }
        BooleanSupplier delegate = pump;
        return delegate != null && delegate.getAsBoolean();
    }

    private static boolean isInsideDrippyEarlyWindow() {
        for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
            if (frame.getClassName().startsWith(DRIPPY_EARLY_PACKAGE)) {
                return true;
            }
        }
        return false;
    }
}
