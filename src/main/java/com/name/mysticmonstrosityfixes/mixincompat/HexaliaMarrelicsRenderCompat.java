package com.name.mysticmonstrosityfixes.mixincompat;

/**
 * Declares the Hexalia/MAR Relics redirect clash for {@link RedirectClashFix}. Both mods redirect
 * the same {@code EntityModel.renderToBuffer} call inside {@code LivingEntityRenderer.render}.
 * The helper detaches only those matching redirects before Mixin applies them, and the bridge
 * mixin applies both mods' rules in one combined handler.
 * <p>
 * This class runs while Mixin is still selecting configs, so it deliberately references no game
 * or mod classes. The combined rule lives in {@link HexaliaMarrelicsRenderRuntime}, which is only
 * loaded from the applied mixin.
 */
public final class HexaliaMarrelicsRenderCompat {
    private static final String OPTION = "mixin.fixes.hexalia_marrelics_veil_render";
    private static final String HEXALIA_CONFIG = "hexalia-common.mixins.json";
    private static final String MARRELIC_CONFIG = "mixins.marrelics.json";
    private static final String HEXALIA_MIXIN = "net.astralya.hexalia.mixin.VeilPlayerRenderMixin";
    private static final String MARRELIC_MIXIN = "com.vladisss.marrelics.mixin.LivingEntityRendererMixin";

    private static final RedirectClashFix CLASH = RedirectClashFix
            .builder(OPTION, "Hexalia/MAR Relics veil rendering")
            .participant("Hexalia", HEXALIA_MIXIN, HEXALIA_CONFIG,
                    HexaliaMarrelicsRenderCompat::isVeilRenderRedirect)
            .participant("MAR Relics", MARRELIC_MIXIN, MARRELIC_CONFIG,
                    HexaliaMarrelicsRenderCompat::isVeilRenderRedirect)
            .build();

    private HexaliaMarrelicsRenderCompat() {
    }

    public static boolean installIfEnabled() {
        return CLASH.installIfEnabled();
    }

    public static boolean isConflictPresent() {
        return CLASH.isConflictPresent();
    }

    private static boolean isVeilRenderRedirect(RedirectConflictSupport.RedirectCall call) {
        boolean method = RedirectConflictSupport.methodMatches(call, "render")
                || RedirectConflictSupport.methodMatches(call, "m_7392_");
        boolean target = RedirectConflictSupport.targetsContain(call, "EntityModel;renderToBuffer")
                || RedirectConflictSupport.targetsContain(call, "EntityModel;m_7695_");
        return method && target;
    }
}
