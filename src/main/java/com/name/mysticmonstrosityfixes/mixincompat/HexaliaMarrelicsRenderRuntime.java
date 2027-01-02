package com.name.mysticmonstrosityfixes.mixincompat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Runtime half of the Hexalia/MAR Relics veil-render bridge. Loaded only from the bridge mixin's
 * handler so the partner helper classes are not resolved while Mixin is selecting configs.
 */
public final class HexaliaMarrelicsRenderRuntime {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String VEIL_APPEARANCE = "net.astralya.hexalia.effect.VeilAppearance";
    private static final String SHADOW_REGISTRY = "com.vladisss.marrelics.client.ClientShadowRegistry";
    private static final String MASKED_HUMANOID =
            "com.vladisss.marrelics.client.render.InsatiablePossessionFirstPersonBody";
    private static final MethodType DRAW_TYPE = MethodType.methodType(
            void.class, Model.class, PoseStack.class, VertexConsumer.class,
            int.class, int.class, float.class, float.class, float.class, float.class);

    private static volatile boolean resolved;
    private static volatile Class<?> veilAppearance;
    private static volatile MethodHandle veilCheck;
    private static volatile MethodHandle shadowCheck;
    private static volatile MethodHandle drawMaskedHumanoid;

    private HexaliaMarrelicsRenderRuntime() {
    }

    /**
     * Applies both mods' color adjustments and then uses MAR Relics' masked humanoid draw path.
     * Falls back to vanilla model rendering when that helper is unavailable or fails.
     */
    public static void render(
            EntityModel<?> model, PoseStack poseStack, VertexConsumer vertexConsumer,
            int packedLight, int packedOverlay, float red, float green, float blue, float alpha,
            LivingEntity entity
    ) {
        resolveHandles();
        if (entity != null) {
            if (isVeiled(entity) && !entity.isInvisible()) {
                alpha *= 0.65F;
            }
            if (isShadow(entity)) {
                red *= 0.34F;
                green *= 0.34F;
                blue *= 0.34F;
                alpha *= 0.72F;
            }
        }
        MethodHandle draw = drawMaskedHumanoid;
        if (draw != null) {
            try {
                draw.invokeExact((Model) model, poseStack, vertexConsumer, packedLight, packedOverlay,
                        red, green, blue, alpha);
                return;
            } catch (Throwable throwable) {
                drawMaskedHumanoid = null;
                LOGGER.debug("Could not call MAR Relics' masked humanoid draw helper; using model rendering",
                        throwable);
            }
        }
        model.renderToBuffer(poseStack, vertexConsumer, packedLight, packedOverlay,
                red, green, blue, alpha);
    }

    private static boolean isVeiled(LivingEntity entity) {
        Class<?> type = veilAppearance;
        MethodHandle handle = veilCheck;
        if (type == null || handle == null || !type.isInstance(entity)) {
            return false;
        }
        try {
            return (boolean) handle.invokeExact((Object) entity);
        } catch (Throwable throwable) {
            veilAppearance = null;
            veilCheck = null;
            LOGGER.debug("Could not call Hexalia's veil check; ignoring veil transparency", throwable);
            return false;
        }
    }

    private static boolean isShadow(LivingEntity entity) {
        MethodHandle handle = shadowCheck;
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invokeExact(entity);
        } catch (Throwable throwable) {
            shadowCheck = null;
            LOGGER.debug("Could not call MAR Relics' shadow check; ignoring shadow darkening", throwable);
            return false;
        }
    }

    private static void resolveHandles() {
        if (resolved) {
            return;
        }
        synchronized (HexaliaMarrelicsRenderRuntime.class) {
            if (resolved) {
                return;
            }
            try {
                Class<?> veilType = Class.forName(
                        VEIL_APPEARANCE, false, RedirectConflictSupport.resourceLoader());
                MethodHandle veil = MethodHandles.publicLookup()
                        .findVirtual(veilType, "hexalia$isVeiled",
                                MethodType.methodType(boolean.class))
                        .asType(MethodType.methodType(boolean.class, Object.class));
                veilAppearance = veilType;
                veilCheck = veil;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
                LOGGER.debug("Could not resolve Hexalia's veil appearance check", exception);
            }
            try {
                Class<?> shadowType = Class.forName(
                        SHADOW_REGISTRY, false, RedirectConflictSupport.resourceLoader());
                MethodHandle shadow = MethodHandles.publicLookup()
                        .findStatic(shadowType, "isShadow",
                                MethodType.methodType(boolean.class, Entity.class))
                        .asType(MethodType.methodType(boolean.class, LivingEntity.class));
                shadowCheck = shadow;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
                LOGGER.debug("Could not resolve MAR Relics' shadow check", exception);
            }
            try {
                Class<?> bodyType = Class.forName(
                        MASKED_HUMANOID, false, RedirectConflictSupport.resourceLoader());
                drawMaskedHumanoid = MethodHandles.publicLookup()
                        .findStatic(bodyType, "drawMaskedHumanoid", DRAW_TYPE);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
                LOGGER.debug("Could not resolve MAR Relics' masked humanoid draw helper", exception);
            }
            resolved = true;
        }
    }
}
