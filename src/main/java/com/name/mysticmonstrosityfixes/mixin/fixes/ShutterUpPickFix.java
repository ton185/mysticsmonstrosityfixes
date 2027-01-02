package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.shutterup.ShutterUpBridge;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ShutterUp 2.0.0 ships no refmap, so its Entity.pick injector cannot find the SRG-named method
 * in a production client and aborts class transformation. The {@code @Unique} pick method below
 * carries the unmapped name its injector resolves against; our own Inject is remapped by this mod's
 * refmap and applies the open-shutter pick check to the real method.
 */
@Mixin(Entity.class)
public class ShutterUpPickFix {
    @SuppressWarnings("unused")
    @Unique
    private HitResult pick(double reach, float partialTicks, boolean hitFluids) {
        return null;
    }

    @Inject(method = "pick", at = @At("RETURN"), cancellable = true, require = 0, expect = 0)
    private void mysticmonstrosityfixes$pickThroughOpenShutters(double reach, float partialTicks,
            boolean hitFluids, CallbackInfoReturnable<HitResult> cir) {
        Entity self = (Entity) (Object) this;
        Vec3 eye = self.getEyePosition(partialTicks);
        Vec3 end = eye.add(self.getViewVector(partialTicks).scale(reach));
        BlockHitResult shutterHit = ShutterUpBridge.clipOpenLeaves(self.level(), eye, end);
        if (shutterHit == null) {
            return;
        }
        HitResult current = cir.getReturnValue();
        if (current != null && current.getType() != HitResult.Type.MISS
                && current.getLocation().distanceToSqr(eye) <= shutterHit.getLocation().distanceToSqr(eye)) {
            return;
        }
        cir.setReturnValue(shutterHit);
    }
}
