package com.name.mysticmonstrosityfixes;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Map;

public final class MysticMixinConfigSpec {

    public static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        for (Map.Entry<String, Boolean> entry : MysticMixinConfig.defaults().entrySet()) {
            String key = entry.getKey();
            builder.comment(MysticMixinConfig.comment(key))
                    .define(MysticMixinConfig.tomlPath(key), entry.getValue());
        }
        for (Map.Entry<String, Integer> entry : MysticMixinConfig.intDefaults().entrySet()) {
            String key = entry.getKey();
            builder.comment(MysticMixinConfig.intComment(key))
                    .define(MysticMixinConfig.intTomlPath(key), entry.getValue());
        }
        SPEC = builder.build();
    }

    private MysticMixinConfigSpec() {
    }
}
