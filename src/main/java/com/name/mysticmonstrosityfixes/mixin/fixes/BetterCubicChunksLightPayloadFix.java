package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.fallingcloud.bettercubicchunks.chunk.CubicColumnState;
import dev.fallingcloud.bettercubicchunks.chunk.ICubicColumn;
import dev.fallingcloud.bettercubicchunks.net.CubeDataPayload;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * If the server light engine has not allocated a sky layer by the time a cube is sent, the client
 * receives no sky-light optional. The client's cubic sky engine deliberately trusts server light,
 * so the cube stays dark. Fill the open-sky part from the column's top solid when the layer is
 * absent; this is also what keeps sky islands lit when their cube is at a height the normal column
 * heightmap does not describe.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.net.CubeDataPayload", remap = false)
public class BetterCubicChunksLightPayloadFix {

    @Inject(method = "of", at = @At("RETURN"), cancellable = true, remap = false)
    private static void mysticmonstrosityfixes$addMissingSkyLight(
            LevelChunk chunk, int sectionIndex, LevelLightEngine lightEngine, int absentNeighbours,
            CallbackInfoReturnable<CubeDataPayload> callback
    ) {
        CubeDataPayload payload = callback.getReturnValue();
        if (payload == null || payload.skyLight().map(bytes -> bytes.length > 0).orElse(false)) {
            return;
        }

        LevelChunkSection section = chunk.getSections()[sectionIndex];
        if (section == null) {
            return;
        }

        CubicColumnState state = ((ICubicColumn) chunk).bcc$state();
        int sectionY = chunk.getSectionYFromSectionIndex(sectionIndex);
        int baseY = sectionY << 4;
        ChunkSkyLightSources sources = chunk.getSkyLightSources();
        int minY = chunk.getMinBuildHeight();
        DataLayer layer = new DataLayer();
        int filled = 0;

        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int top = state == null ? Integer.MIN_VALUE : state.occlusionHeight(x, z);
                if (top != Integer.MIN_VALUE) {
                    if (top > baseY + 15) {
                        // Solid ground is above this cube; it has no open-sky light.
                        continue;
                    }
                    if (top <= baseY) {
                        // The highest occluder is below this cube: fill the whole column without
                        // scanning every block. This is the common case for sky islands.
                        for (int y = 0; y < 16; y++) {
                            layer.set(x, y, z, 15);
                            filled++;
                        }
                        continue;
                    }
                } else {
                    top = sources.getLowestSourceY(x, z);
                    if (top == Integer.MIN_VALUE) {
                        top = minY;
                    }
                }

                int highest = -1;
                for (int y = 15; y >= 0; y--) {
                    if (section.getBlockState(x, y, z).canOcclude()) {
                        highest = y;
                        break;
                    }
                }

                int from = Math.max(top, baseY + highest + 1);
                for (int y = Math.max(0, from - baseY); y < 16; y++) {
                    layer.set(x, y, z, 15);
                    filled++;
                }
            }
        }

        byte[] data = filled == 0 ? new byte[0] : layer.getData();
        callback.setReturnValue(new CubeDataPayload(
                payload.dimension(),
                payload.cubeKey(),
                payload.sectionData(),
                Optional.of(data),
                payload.blockLight(),
                payload.blockEntities(),
                payload.absentNeighbours()
        ));
    }
}
