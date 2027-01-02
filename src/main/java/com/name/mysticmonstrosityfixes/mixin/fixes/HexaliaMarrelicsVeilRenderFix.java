package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.name.mysticmonstrosityfixes.mixincompat.HexaliaMarrelicsRenderRuntime;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Combined redirect for the {@code EntityModel.renderToBuffer} call shared by Hexalia and MAR
 * Relics. Each mod's own redirect is detached at startup by
 * {@link com.name.mysticmonstrosityfixes.mixincompat.HexaliaMarrelicsRenderCompat}; this bridge
 * applies Hexalia's veil alpha and MAR Relics' shadow tint and masked humanoid draw together.
 */
@Mixin(value = LivingEntityRenderer.class, priority = 1_000_000)
public abstract class HexaliaMarrelicsVeilRenderFix {

    @Redirect(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"
            ),
            require = 0,
            expect = 0
    )
    private void mysticmonstrosityfixes$renderVeiledShadow(
            EntityModel<?> model, PoseStack poseStack, VertexConsumer vertexConsumer,
            int packedLight, int packedOverlay, float red, float green, float blue, float alpha,
            LivingEntity entity
    ) {
        HexaliaMarrelicsRenderRuntime.render(
                model, poseStack, vertexConsumer, packedLight, packedOverlay,
                red, green, blue, alpha, entity);
    }
}
