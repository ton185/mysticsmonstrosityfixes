package com.name.mysticmonstrosityfixes.mixincompat;

/**
 * Declares the Apprentice Codex/Goety Iron spell redirect clashes for {@link RedirectClashFix}.
 * Both mods redirect the same Irons Spellbooks cooldown and continuous-cast checks. The helper
 * detaches only those matching redirects from the prepared partner mixins; every other injector
 * stays in place, and the bridge mixins apply both sets of rules together.
 * <p>
 * This class runs while Mixin is still selecting configs, so it deliberately references no game
 * classes. The combined rules live in {@link ApprenticeCodexGoetyIronRuntime}, which is only
 * loaded from the applied mixins.
 */
public final class ApprenticeCodexGoetyIronCompat {
    private static final String OPTION = "mixin.fixes.apprentice_codex_goety_iron_conflict";
    private static final String APPRENTICE_CONFIG = "mixins.apprenticecodex.json";
    private static final String GOETY_CONFIG = "goetyiron.mixins.json";
    private static final String APPRENTICE_SPELL_MIXIN = "jp.aquafactory.apprenticecodex.mixin.AbstractSpellMixin";
    private static final String APPRENTICE_MAGIC_MIXIN = "jp.aquafactory.apprenticecodex.mixin.MagicManagerMixin";
    private static final String GOETY_SPELL_MIXIN = "com.k1sak1.goetyiron.mixin.AbstractSpellMixin";
    private static final String GOETY_MAGIC_MIXIN = "com.k1sak1.goetyiron.mixin.MagicManagerMixin";

    private static final RedirectClashFix COOLDOWN_CLASH = RedirectClashFix
            .builder(OPTION, "Apprentice Codex/Goety Iron cooldown")
            .participant("Apprentice Codex", APPRENTICE_SPELL_MIXIN, APPRENTICE_CONFIG,
                    ApprenticeCodexGoetyIronCompat::isCooldownHelperRedirect)
            .participant("Goety Iron", GOETY_SPELL_MIXIN, GOETY_CONFIG,
                    ApprenticeCodexGoetyIronCompat::isCooldownHelperRedirect)
            .build();

    private static final RedirectClashFix MAGIC_MANAGER_CLASH = RedirectClashFix
            .builder(OPTION, "Apprentice Codex/Goety Iron continuous casting")
            .participant("Apprentice Codex", APPRENTICE_MAGIC_MIXIN, APPRENTICE_CONFIG,
                    ApprenticeCodexGoetyIronCompat::isMagicManagerHelperRedirect)
            .participant("Goety Iron", GOETY_MAGIC_MIXIN, GOETY_CONFIG,
                    ApprenticeCodexGoetyIronCompat::isMagicManagerHelperRedirect)
            .build();

    private ApprenticeCodexGoetyIronCompat() {
    }

    public static boolean installIfEnabled() {
        boolean cooldown = COOLDOWN_CLASH.installIfEnabled();
        boolean magicManager = MAGIC_MANAGER_CLASH.installIfEnabled();
        return cooldown || magicManager;
    }

    public static boolean isCooldownConflictPresent() {
        return COOLDOWN_CLASH.isConflictPresent();
    }

    public static boolean isMagicManagerConflictPresent() {
        return MAGIC_MANAGER_CLASH.isConflictPresent();
    }

    public static boolean isCooldownHelperRedirect(RedirectConflictSupport.RedirectCall call) {
        return RedirectConflictSupport.methodMatches(call, "canBeCastedBy")
                && RedirectConflictSupport.targetsContain(call, "PlayerCooldowns;isOnCooldown");
    }

    public static boolean isMagicManagerHelperRedirect(RedirectConflictSupport.RedirectCall call) {
        return RedirectConflictSupport.methodMatches(call, "lambda$tick$0")
                && RedirectConflictSupport.targetsContain(call, "MagicData;isCasting");
    }
}
