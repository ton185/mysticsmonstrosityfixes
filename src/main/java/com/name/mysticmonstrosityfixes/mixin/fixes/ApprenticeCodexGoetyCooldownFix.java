package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.mixincompat.ApprenticeCodexGoetyIronCompat;
import com.name.mysticmonstrosityfixes.mixincompat.ApprenticeCodexGoetyIronRuntime;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerCooldowns;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Combined cooldown check for Irons Spellbooks. Apprentice Codex's quickcast and elemental bow
 * bypasses and Goety Iron's active arcane-cast bypass all apply to the same cooldown lookup; the
 * partner redirects are detached by {@link ApprenticeCodexGoetyIronCompat}.
 */
@Mixin(value = AbstractSpell.class, priority = 1_000_000, remap = false)
public abstract class ApprenticeCodexGoetyCooldownFix {

    @Redirect(
            method = "canBeCastedBy",
            at = @At(
                    value = "INVOKE",
                    target = "Lio/redspace/ironsspellbooks/capabilities/magic/PlayerCooldowns;isOnCooldown(Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;)Z"
            ),
            remap = false,
            require = 0,
            expect = 0
    )
    private boolean mysticmonstrosityfixes$combineCooldownBypasses(
            PlayerCooldowns cooldowns, AbstractSpell spell, int spellLevel, CastSource castSource,
            MagicData magicData, Player player
    ) {
        if (ApprenticeCodexGoetyIronRuntime.bypassesCooldown(player, spell)) {
            return false;
        }
        if (ApprenticeCodexGoetyIronRuntime.hasActiveArcaneCast(magicData, spell.getSpellId())) {
            return false;
        }
        return cooldowns.isOnCooldown(spell);
    }
}
