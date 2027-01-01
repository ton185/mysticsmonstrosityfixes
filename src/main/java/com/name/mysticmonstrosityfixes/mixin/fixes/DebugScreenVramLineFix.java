package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.process_memory.ProcessMemoryUsage;
import com.name.mysticmonstrosityfixes.vram_usage.VramUsage;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Adds a VRAM usage line and a total process memory line directly below the heap allocation lines
 * on the F3 debug screen. The total memory line includes the whole Java process (heap, off-heap,
 * native memory and memory paged out to swap or the page file), not just the JVM heap. Each line
 * is skipped when its source cannot read a value instead of showing an error or a bogus value.
 */
@Mixin(DebugScreenOverlay.class)
public class DebugScreenVramLineFix {

    @Inject(method = "getSystemInformation", at = @At("RETURN"))
    private void mysticmonstrosityfixes$addMemoryLines(CallbackInfoReturnable<List<String>> cir) {
        try {
            List<String> lines = cir.getReturnValue();
            if (lines == null) {
                return;
            }
            String vramLine = VramUsage.debugLine();
            String totalLine = ProcessMemoryUsage.debugLine();
            if (vramLine == null && totalLine == null) {
                return;
            }
            int allocatedAt = -1;
            int vramAt = -1;
            int totalAt = -1;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                if (allocatedAt < 0 && line.startsWith("Allocated:")) {
                    allocatedAt = i;
                } else if (vramAt < 0 && line.startsWith("VRAM:")) {
                    vramAt = i;
                } else if (totalAt < 0 && line.startsWith("Total Mem:")) {
                    totalAt = i;
                }
            }
            if (vramAt < 0 && vramLine != null) {
                if (allocatedAt < 0) {
                    return;
                }
                lines.add(allocatedAt + 1, vramLine);
                vramAt = allocatedAt + 1;
            }
            if (totalAt < 0 && totalLine != null) {
                if (vramAt >= 0) {
                    lines.add(vramAt + 1, totalLine);
                } else if (allocatedAt >= 0) {
                    lines.add(allocatedAt + 1, totalLine);
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
