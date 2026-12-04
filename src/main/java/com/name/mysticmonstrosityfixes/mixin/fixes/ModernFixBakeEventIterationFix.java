package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.model.BakeEventModelView;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import org.embeddedt.modernfix.neoforge.dynresources.ModelBakeEventHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

@Mixin(value = ModelBakeEventHelper.EmulatedModelRegistry.class, remap = false)
public abstract class ModernFixBakeEventIterationFix {
    @Shadow
    @Final
    private Set<ModelResourceLocation> ourModelLocations;

    @Shadow
    @Final
    private String modId;

    @Shadow
    protected abstract Map<ModelResourceLocation, BakedModel> delegate();

    @Inject(method = "entrySet", at = @At("RETURN"), cancellable = true, remap = false)
    private void mysticmonstrosityfixes$restrictEntrySet(
            CallbackInfoReturnable<Set<Map.Entry<ModelResourceLocation, BakedModel>>> callback
    ) {
        callback.setReturnValue(BakeEventModelView.entrySet(this.mysticmonstrosityfixes$registry(), this.mysticmonstrosityfixes$visibleLocations()));
    }

    @Inject(method = "keySet", at = @At("RETURN"), cancellable = true, remap = false)
    private void mysticmonstrosityfixes$restrictKeySet(
            CallbackInfoReturnable<Set<ModelResourceLocation>> callback
    ) {
        callback.setReturnValue(Collections.unmodifiableSet(
                BakeEventModelView.keySet(this.mysticmonstrosityfixes$registry(), this.mysticmonstrosityfixes$visibleLocations())
        ));
    }

    @Inject(method = "replaceAll", at = @At("HEAD"), cancellable = true, remap = false)
    private void mysticmonstrosityfixes$restrictReplaceAll(
            BiFunction<? super ModelResourceLocation, ? super BakedModel, ? extends BakedModel> function,
            CallbackInfo callback
    ) {
        Map<ModelResourceLocation, BakedModel> registry = this.mysticmonstrosityfixes$registry();
        for (ModelResourceLocation location : this.mysticmonstrosityfixes$visibleLocations()) {
            boolean needsReplacement;
            try {
                needsReplacement = function.apply(location, null) != null;
            } catch (Throwable ignored) {
                needsReplacement = true;
            }
            if (!needsReplacement) {
                continue;
            }
            BakedModel existing = registry.get(location);
            BakedModel replacement = function.apply(location, existing);
            if (replacement != existing) {
                registry.put(location, replacement);
            }
        }
        callback.cancel();
    }

    private Set<ModelResourceLocation> mysticmonstrosityfixes$visibleLocations() {
        Set<ModelResourceLocation> visible = new LinkedHashSet<>();
        for (ModelResourceLocation location : this.ourModelLocations) {
            if (this.modId.equals(location.id().getNamespace())) {
                visible.add(location);
            }
        }
        Map<ModelResourceLocation, BakedModel> registry = this.delegate();
        if (registry != null) {
            for (ModelResourceLocation location : registry.keySet()) {
                if (this.ourModelLocations.contains(location)) {
                    visible.add(location);
                }
            }
        }
        return visible;
    }

    @SuppressWarnings("unchecked")
    private Map<ModelResourceLocation, BakedModel> mysticmonstrosityfixes$registry() {
        return (Map<ModelResourceLocation, BakedModel>) (Object) this;
    }
}
