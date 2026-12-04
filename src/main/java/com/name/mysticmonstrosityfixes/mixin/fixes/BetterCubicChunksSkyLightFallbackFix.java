package com.name.mysticmonstrosityfixes.mixin.fixes;

import dev.fallingcloud.bettercubicchunks.chunk.CubicColumnState;
import dev.fallingcloud.bettercubicchunks.server.CubeApplier;
import dev.fallingcloud.bettercubicchunks.server.light.CubeLightBatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A cube can be marked LIT before the light engine has allocated a sky layer. BCC's repair pass
 * only streams a sky layer when one already exists, so the cube is sent with no sky data and the
 * client (which trusts server sky light in cubic dimensions) keeps it dark. Sky islands and open
 * high-altitude cubes are the usual victims.
 * <p>
 * If the layer is missing or empty, rebuild the open-sky part locally: find the highest solid block
 * in each column of the cube and fill sky light 15 above it, but only at or above the column's sky
 * source. That lights sky islands without lighting caves under the surface. Queue the layer and add
 * one light check so BCC's normal light wait/recheck runs again.
 */
@Pseudo
@Mixin(targets = "dev.fallingcloud.bettercubicchunks.server.CubeApplier", remap = false)
public class BetterCubicChunksSkyLightFallbackFix {

    @Shadow
    private ThreadedLevelLightEngine lightEngine;

    @Inject(method = "scanSkyLight", at = @At("HEAD"), remap = false)
    private void mysticmonstrosityfixes$fillMissingSkyLayer(
            LevelChunk column, CubicColumnState state, int index, CubeLightBatch batch, CallbackInfo callback
    ) {
        int sectionY = state.sectionYOfIndex(index);
        SectionPos sectionPos = SectionPos.of(column.getPos(), sectionY);
        DataLayer existing = this.lightEngine.getLayerListener(LightLayer.SKY).getDataLayerData(sectionPos);
        if (existing != null && !existing.isEmpty()) {
            return;
        }

        LevelChunkSection section = column.getSections()[index];
        if (section == null || section.hasOnlyAir()) {
            return;
        }

        ChunkSkyLightSources sources = column.getSkyLightSources();
        int baseY = sectionY << 4;
        int minY = column.getMinBuildHeight();
        DataLayer layer = new DataLayer();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        long check = Long.MIN_VALUE;

        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int globalTop = state.occlusionHeight(x, z);
                if (globalTop != Integer.MIN_VALUE && globalTop > baseY + 15) {
                    // Something solid above this cube: the whole column is shaded, not open sky.
                    continue;
                }

                if (globalTop != Integer.MIN_VALUE && globalTop <= baseY) {
                    // The highest occluder is below this cube, so every block in the column is
                    // open sky. Skip the per-block scan; this is the common case above terrain.
                    for (int y = 0; y < 16; y++) {
                        layer.set(x, y, z, 15);
                        if (check == Long.MIN_VALUE) {
                            check = pos.set(SectionPos.sectionToBlockCoord(column.getPos().x) + x, baseY + y,
                                    SectionPos.sectionToBlockCoord(column.getPos().z) + z).asLong();
                        }
                    }
                    continue;
                }

                int source = globalTop != Integer.MIN_VALUE ? globalTop : sources.getLowestSourceY(x, z);
                if (source == Integer.MIN_VALUE) {
                    source = minY;
                }

                int highest = -1;
                for (int y = 15; y >= 0; y--) {
                    if (section.getBlockState(x, y, z).canOcclude()) {
                        highest = y;
                        break;
                    }
                }

                int fillFrom = Math.max(source, baseY + highest + 1);
                if (fillFrom > baseY + 15) {
                    continue;
                }

                for (int y = Math.max(0, fillFrom - baseY); y < 16; y++) {
                    layer.set(x, y, z, 15);
                    if (check == Long.MIN_VALUE) {
                        check = pos.set(SectionPos.sectionToBlockCoord(column.getPos().x) + x, baseY + y,
                                SectionPos.sectionToBlockCoord(column.getPos().z) + z).asLong();
                    }
                }
            }
        }

        if (check != Long.MIN_VALUE) {
            this.lightEngine.queueSectionData(LightLayer.SKY, sectionPos, layer);
            // Make the repair pass return true, which schedules the normal light wait/recheck.
            batch.check(check);
        }
    }
}
