package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.AtlasDownscaling;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.neoforged.neoforge.client.textures.SpriteContentsConstructor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collection;

/**
 * NeoForge 1.21.1 creates sprites through a {@link SpriteContentsConstructor} supplied to
 * {@link SpriteResourceLoader#loadSprite(ResourceLocation, net.minecraft.server.packs.resources.Resource, SpriteContentsConstructor)}.
 * {@link SpriteResourceLoader} is an interface in 1.21.1, so the loader itself is wrapped when the
 * atlas is loaded. Wrapping the constructor keeps the downscaling compatible with every atlas source.
 */
@Mixin(SpriteLoader.class)
public class AtlasDownscalingFix {

    @Redirect(
            method = "loadAndStitch(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/resources/ResourceLocation;ILjava/util/concurrent/Executor;Ljava/util/Collection;)Ljava/util/concurrent/CompletableFuture;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/texture/atlas/SpriteResourceLoader;create(Ljava/util/Collection;)Lnet/minecraft/client/renderer/texture/atlas/SpriteResourceLoader;"
            )
    )
    private static SpriteResourceLoader mmf$wrapLoader(Collection<MetadataSectionSerializer<?>> sectionSerializers) {
        SpriteResourceLoader delegate = SpriteResourceLoader.create(sectionSerializers);
        return (name, resource, constructor) -> delegate.loadSprite(
                name,
                resource,
                (spriteName, frameSize, image, metadata) -> AtlasDownscaling.create(constructor, spriteName, frameSize, image, metadata)
        );
    }
}
