package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.mojang.blaze3d.platform.NativeImage;
import com.name.mysticmonstrosityfixes.AtlasDownscaling;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.neoforge.client.textures.SpriteContentsConstructor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * NeoForge 1.21.1 creates sprites through a {@link SpriteContentsConstructor} supplied to
 * {@link SpriteResourceLoader#loadSprite(ResourceLocation, net.minecraft.server.packs.resources.Resource, SpriteContentsConstructor)}.
 * Wrapping that constructor keeps the downscaling compatible with every atlas source.
 */
@Mixin(SpriteResourceLoader.class)
public class AtlasDownscalingFix {

    @Redirect(
            method = "loadSprite",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/client/textures/SpriteContentsConstructor;create(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/resources/metadata/animation/FrameSize;Lcom/mojang/blaze3d/platform/NativeImage;Lnet/minecraft/server/packs/resources/ResourceMetadata;)Lnet/minecraft/client/renderer/texture/SpriteContents;",
                    remap = false
            )
    )
    private static SpriteContents mmf$downscaleSprite(
            SpriteContentsConstructor constructor,
            ResourceLocation name,
            FrameSize frameSize,
            NativeImage image,
            ResourceMetadata metadata) {
        return AtlasDownscaling.create(constructor, name, frameSize, image, metadata);
    }
}
