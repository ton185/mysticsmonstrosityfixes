package com.name.mysticmonstrosityfixes.mixincompat;

/**
 * Declares the Spiral Abyss/MAR Relics redirect clash for {@link RedirectClashFix}. Both mods
 * redirect the same {@code AttributeInstance.calculateValue} clamp; the helper detaches only those
 * matching redirects before Mixin applies them, and the bridge mixin applies both range rules in
 * one combined handler.
 * <p>
 * This class runs while Mixin is still selecting configs, so it deliberately references no game
 * classes. The combined rule itself lives in {@link SpiralAbyssMarrelicsHealthRuntime}, which is
 * only loaded from the applied mixin.
 */
public final class SpiralAbyssMarrelicsHealthCompat {
    private static final String OPTION = "mixin.fixes.spiral_abyss_marrelics_health_range";
    private static final String SPIRAL_CONFIG = "spiral_abyss.mixins.json";
    private static final String MARRELIC_CONFIG = "mixins.marrelics.json";
    private static final String SPIRAL_MIXIN = "com.pla.spiral_abyss.mixin.AbyssHealthAttributeMixin";
    private static final String MARRELIC_MIXIN = "com.vladisss.marrelics.mixin.InsatiableHealthRangeMixin";

    private static final RedirectClashFix CLASH = RedirectClashFix
            .builder(OPTION, "Spiral Abyss/MAR Relics health")
            .participant("Spiral Abyss", SPIRAL_MIXIN, SPIRAL_CONFIG,
                    SpiralAbyssMarrelicsHealthCompat::isHealthRedirect)
            .participant("MAR Relics", MARRELIC_MIXIN, MARRELIC_CONFIG,
                    SpiralAbyssMarrelicsHealthCompat::isHealthRedirect)
            .build();

    private SpiralAbyssMarrelicsHealthCompat() {
    }

    public static boolean installIfEnabled() {
        return CLASH.installIfEnabled();
    }

    public static boolean isConflictPresent() {
        return CLASH.isConflictPresent();
    }

    public static boolean isHealthRedirect(RedirectConflictSupport.RedirectCall call) {
        boolean method = RedirectConflictSupport.methodMatches(call, "calculateValue")
                || RedirectConflictSupport.methodMatches(call, "m_22137_");
        boolean target = RedirectConflictSupport.targetsContain(call, "Attribute;sanitizeValue(D)D")
                || RedirectConflictSupport.targetsContain(call, "Attribute;m_6740_(D)D");
        return method && target;
    }
}
