package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.cubic.CubicSkyIslandShadow;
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
 * <p>
 * BCC also removes sky light down the whole column under a sky island. The client is sent that dark
 * layer, so the air between the island and the ground is black even though it is open air. For
 * dark cubes below a sky island's underside, replace the sent layer with the bounded shadow pattern
 * from {@link CubicSkyIslandShadow}: a configurable shadow below the island, then light 15 until
 * the ground. A layer that already contains light is left alone, so the island surface, tree
 * canopies and surface terrain keep their real BCC shading. The ground and caves below it keep
 * BCC's normal light.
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
        if (payload == null) {
            return;
        }

        LevelChunkSection section = chunk.getSections()[sectionIndex];
        if (section == null) {
            return;
        }

        CubicColumnState state = ((ICubicColumn) chunk).bcc$state();
        int sectionY = chunk.getSectionYFromSectionIndex(sectionIndex);
        int baseY = sectionY << 4;
        byte[] existingBytes = payload.skyLight().orElse(null);
        boolean hasSkyData = existingBytes != null && existingBytes.length >= DataLayer.SIZE;
        // A cube with some server light keeps that light for the non-island columns. The
        // under-island columns are checked individually below, so a tree canopy or a lit island
        // edge inside the same cube is not replaced by the synthetic pattern.
        boolean darkCube = !hasSkyData || !mysticmonstrosityfixes$hasLight(existingBytes);

        boolean hasSkyIsland = false;
        for (int z = 0; z < 16 && !hasSkyIsland; z++) {
            for (int x = 0; x < 16; x++) {
                if (CubicSkyIslandShadow.hasSkyIslandAbove(state, baseY, x, z)) {
                    hasSkyIsland = true;
                    break;
                }
            }
        }

        DataLayer layer = hasSkyData ? new DataLayer(existingBytes.clone()) : new DataLayer();
        boolean changed = false;

        if (hasSkyIsland) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    if (CubicSkyIslandShadow.hasSkyIslandAbove(state, baseY, x, z)) {
                        changed |= CubicSkyIslandShadow.fillColumn(chunk, section, layer, baseY, x, z, state);
                    }
                }
            }
        }

        if (darkCube) {
            changed |= mysticmonstrosityfixes$fillOpenSky(chunk, section, state, layer, sectionY, sectionIndex);
        }

        if (!changed) {
            return;
        }

        callback.setReturnValue(new CubeDataPayload(
                payload.dimension(),
                payload.cubeKey(),
                payload.sectionData(),
                Optional.of(layer.getData()),
                payload.blockLight(),
                payload.blockEntities(),
                payload.absentNeighbours()
        ));
    }

    private static boolean mysticmonstrosityfixes$hasLight(byte[] data) {
        for (byte value : data) {
            if (value != 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Existing fallback for cubes with no sky layer at all or a layer that is completely dark.
     * Sky-island columns are handled above; this fills the rest of the cube from its normal
     * column source.
     */
    private static boolean mysticmonstrosityfixes$fillOpenSky(
            LevelChunk chunk, LevelChunkSection section, CubicColumnState state,
            DataLayer layer, int sectionY, int sectionIndex
    ) {
        int baseY = sectionY << 4;
        ChunkSkyLightSources sources = chunk.getSkyLightSources();
        int minY = chunk.getMinBuildHeight();
        boolean changed = false;

        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                if (CubicSkyIslandShadow.hasSkyIslandAbove(state, baseY, x, z)) {
                    continue;
                }

                int top = state == null ? Integer.MIN_VALUE : state.occlusionHeight(x, z);
                if (top != Integer.MIN_VALUE) {
                    if (top > baseY + 15) {
                        // Solid ground is above this cube; it has no open-sky light.
                        continue;
                    }
                    if (top <= baseY) {
                        for (int y = 0; y < 16; y++) {
                            layer.set(x, y, z, 15);
                            changed = true;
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
                if (from > baseY + 15) {
                    continue;
                }
                for (int y = Math.max(0, from - baseY); y < 16; y++) {
                    layer.set(x, y, z, 15);
                    changed = true;
                }
            }
        }
        return changed;
    }
}
