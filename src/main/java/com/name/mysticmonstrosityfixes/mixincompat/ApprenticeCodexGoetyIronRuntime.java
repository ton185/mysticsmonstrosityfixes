package com.name.mysticmonstrosityfixes.mixincompat;

import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;

/**
 * Runtime half of the Apprentice Codex/Goety Iron spell bridge. Loaded only from the bridge mixins'
 * handlers so the partner helper classes and {@link Player} are not resolved while Mixin is selecting
 * configs.
 */
public final class ApprenticeCodexGoetyIronRuntime {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String SPELL = "io.redspace.ironsspellbooks.api.spells.AbstractSpell";
    private static final String MAGIC_DATA = "io.redspace.ironsspellbooks.api.magic.MagicData";
    private static final String ARCANE_CAST = "com.k1sak1.goetyiron.arcane.ArcaneCast";
    private static final String QUICKCAST_CARTRIDGE =
            "jp.aquafactory.apprenticecodex.item.curios.quickcastscrollcartridge.QuickcastCartridgeCasting";
    private static final String ELEMENTAL_BOW_CASTING = "jp.aquafactory.apprenticecodex.item.elementalbow.ElementalBowCasting";
    private static final String ELEMENTAL_BOW_PENDING = "jp.aquafactory.apprenticecodex.item.elementalbow.ElementalBowPendingCast";
    private static final String FOCUS_STAFFBOW = "jp.aquafactory.apprenticecodex.item.focusstaffbow.FocusStaffbowCastManager";
    private static final String BULWARK_SHIELD = "jp.aquafactory.apprenticecodex.item.shield.BulwarkGreatshieldRuntime";
    private static final String REFLECTCAST_SHIELD = "jp.aquafactory.apprenticecodex.item.shield.ReflectcastShieldRuntime";

    private static volatile boolean handlesResolved;
    private static volatile MethodHandle quickcastCooldownBypass;
    private static volatile MethodHandle elementalBowCooldownBypass;
    private static volatile MethodHandle[] magicManagerBypasses = new MethodHandle[0];
    private static volatile MethodHandle arcaneCastActive;
    private static volatile MethodHandle arcaneCastTick;

    private ApprenticeCodexGoetyIronRuntime() {
    }

    public static boolean bypassesCooldown(Player player, Object spell) {
        resolveHandles();
        MethodHandle quickcast = quickcastCooldownBypass;
        if (quickcast != null) {
            try {
                if ((boolean) quickcast.invokeExact(player, spell)) {
                    return true;
                }
            } catch (Throwable throwable) {
                LOGGER.debug("Could not call Apprentice Codex's quickcast cooldown bypass", throwable);
            }
        }
        MethodHandle bow = elementalBowCooldownBypass;
        if (bow != null) {
            try {
                if ((boolean) bow.invokeExact(player, spell)) {
                    return true;
                }
            } catch (Throwable throwable) {
                LOGGER.debug("Could not call Apprentice Codex's elemental bow cooldown bypass", throwable);
            }
        }
        return false;
    }

    public static boolean bypassesMagicManager(Object magicData) {
        resolveHandles();
        for (MethodHandle handle : magicManagerBypasses) {
            try {
                if ((boolean) handle.invokeExact(magicData)) {
                    return true;
                }
            } catch (Throwable throwable) {
                LOGGER.debug("Could not call an Apprentice Codex continuous-cast bypass helper", throwable);
            }
        }
        return false;
    }

    public static boolean hasActiveArcaneCast(Object magicData, String spellId) {
        resolveHandles();
        MethodHandle handle = arcaneCastActive;
        if (handle == null) {
            return false;
        }
        try {
            Object cast = (Object) handle.invokeExact(magicData, spellId);
            return cast != null;
        } catch (Throwable throwable) {
            LOGGER.debug("Could not check Goety Iron's active arcane cast", throwable);
            return false;
        }
    }

    public static boolean tickArcaneCast(Object magicData, Player player, boolean baselineCasting) {
        resolveHandles();
        MethodHandle handle = arcaneCastTick;
        if (handle == null) {
            return baselineCasting;
        }
        try {
            return (boolean) handle.invokeExact(magicData, player);
        } catch (Throwable throwable) {
            LOGGER.debug("Could not tick Goety Iron's arcane cast", throwable);
            return baselineCasting;
        }
    }

    private static void resolveHandles() {
        if (handlesResolved) {
            return;
        }
        synchronized (ApprenticeCodexGoetyIronRuntime.class) {
            if (handlesResolved) {
                return;
            }
            quickcastCooldownBypass = playerSpellBoolean(QUICKCAST_CARTRIDGE, "bypassCooldown");
            elementalBowCooldownBypass = playerSpellBoolean(ELEMENTAL_BOW_CASTING, "isActive");
            List<MethodHandle> bypasses = new ArrayList<>();
            addIfPresent(bypasses, magicDataBoolean(ELEMENTAL_BOW_PENDING, "shouldBypassMagicManager"));
            addIfPresent(bypasses, magicDataBoolean(FOCUS_STAFFBOW, "shouldBypassMagicManager"));
            addIfPresent(bypasses, magicDataBoolean(BULWARK_SHIELD, "shouldBypassMagicManager"));
            addIfPresent(bypasses, magicDataBoolean(REFLECTCAST_SHIELD, "shouldBypassMagicManager"));
            magicManagerBypasses = bypasses.toArray(new MethodHandle[0]);
            arcaneCastActive = arcaneCastActive();
            arcaneCastTick = arcaneCastTick();
            handlesResolved = true;
        }
    }

    private static void addIfPresent(List<MethodHandle> handles, MethodHandle handle) {
        if (handle != null) {
            handles.add(handle);
        }
    }

    private static MethodHandle playerSpellBoolean(String className, String methodName) {
        try {
            Class<?> owner = Class.forName(className, false, RedirectConflictSupport.resourceLoader());
            Class<?> spell = Class.forName(SPELL, false, RedirectConflictSupport.resourceLoader());
            MethodHandle handle = staticHandle(owner, methodName, MethodType.methodType(boolean.class, Player.class, spell));
            return handle == null ? null
                    : handle.asType(MethodType.methodType(boolean.class, Player.class, Object.class));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LOGGER.debug("Could not resolve {}.{}", className, methodName, exception);
            return null;
        }
    }

    private static MethodHandle magicDataBoolean(String className, String methodName) {
        try {
            Class<?> owner = Class.forName(className, false, RedirectConflictSupport.resourceLoader());
            Class<?> magicData = Class.forName(MAGIC_DATA, false, RedirectConflictSupport.resourceLoader());
            MethodHandle handle = staticHandle(owner, methodName, MethodType.methodType(boolean.class, magicData));
            return handle == null ? null : handle.asType(MethodType.methodType(boolean.class, Object.class));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LOGGER.debug("Could not resolve {}.{}", className, methodName, exception);
            return null;
        }
    }

    private static MethodHandle arcaneCastActive() {
        try {
            Class<?> owner = Class.forName(ARCANE_CAST, false, RedirectConflictSupport.resourceLoader());
            Class<?> magicData = Class.forName(MAGIC_DATA, false, RedirectConflictSupport.resourceLoader());
            MethodHandle handle = staticHandle(owner, "active", MethodType.methodType(owner, magicData, String.class));
            return handle == null ? null
                    : handle.asType(MethodType.methodType(Object.class, Object.class, String.class));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LOGGER.debug("Could not resolve Goety Iron's ArcaneCast.active helper", exception);
            return null;
        }
    }

    private static MethodHandle arcaneCastTick() {
        try {
            Class<?> owner = Class.forName(ARCANE_CAST, false, RedirectConflictSupport.resourceLoader());
            Class<?> magicData = Class.forName(MAGIC_DATA, false, RedirectConflictSupport.resourceLoader());
            MethodHandle handle = staticHandle(
                    owner, "tick", MethodType.methodType(boolean.class, magicData, Player.class));
            return handle == null ? null
                    : handle.asType(MethodType.methodType(boolean.class, Object.class, Player.class));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            LOGGER.debug("Could not resolve Goety Iron's ArcaneCast.tick helper", exception);
            return null;
        }
    }

    private static MethodHandle staticHandle(Class<?> owner, String methodName, MethodType type) {
        try {
            return MethodHandles.publicLookup().findStatic(owner, methodName, type);
        } catch (IllegalAccessException | NoSuchMethodException exception) {
            try {
                return MethodHandles.privateLookupIn(owner, MethodHandles.lookup()).findStatic(owner, methodName, type);
            } catch (ReflectiveOperationException | RuntimeException second) {
                LOGGER.debug("Could not resolve {}.{}", owner.getName(), methodName, second);
                return null;
            }
        } catch (RuntimeException exception) {
            LOGGER.debug("Could not resolve {}.{}", owner.getName(), methodName, exception);
            return null;
        }
    }
}