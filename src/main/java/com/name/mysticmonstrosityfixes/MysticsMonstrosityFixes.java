package com.name.mysticmonstrosityfixes;

import com.name.mysticmonstrosityfixes.atlasviewer.AtlasViewerMipScreenEvents;
import com.name.mysticmonstrosityfixes.itemcollectors.ItemCollectorsInstantPickupFix;
import com.name.mysticmonstrosityfixes.tweaks.EnchantmentLevelBreakAnvilMixinTweak;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(MysticsMonstrosityFixes.MODID)
public class MysticsMonstrosityFixes {

    public static final String MODID = "mysticmonstrosityfixes";

    public MysticsMonstrosityFixes(ModContainer container, IEventBus modEventBus) {
        container.registerConfig(ModConfig.Type.COMMON, MysticMixinConfigSpec.SPEC);
        EnchantmentLevelBreakAnvilMixinTweak.installIfEnabled();
        if (ModList.get().isLoaded("itemcollectors")
                && MysticMixinConfig.allow("com.name.mysticmonstrosityfixes.mixin.fixes.ItemCollectorBlockEntityMixin")) {
            NeoForge.EVENT_BUS.register(ItemCollectorsInstantPickupFix.class);
        }
        if (ModList.get().isLoaded("atlasviewer")
                && MysticMixinConfig.allow("com.name.mysticmonstrosityfixes.mixin.fixes.AtlasViewerMipLevelsFix")
                && FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.register(AtlasViewerMipScreenEvents.class);
        }
    }
}
