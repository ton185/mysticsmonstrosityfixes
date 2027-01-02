package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.mixincompat.ApprenticeCodexGoetyIronRuntime;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Combined spell-casting gate in MagicManager's player tick. Apprentice Codex skips managed
 * continuous spells when one of its weapons handles the cast, while Goety Iron lets its arcane
 * casts advance through ArcaneCast.tick. Both rules, and the tick's side effects, are preserved.
 */
@Mixin(value = MagicManager.class, priority = 1_000_000, remap = false)
public abstract class ApprenticeCodexGoetyMagicManagerFix {

    @Redirect(
            method = "lambda$tick$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lio/redspace/ironsspellbooks/api/magic/MagicData;isCasting()Z",
                    ordinal = 0
            ),
            remap = false,
            require = 0,
            expect = 0
    )
    private boolean mysticmonstrosityfixes$combineMagicManagerCasting(
            MagicData magicData, boolean regenPlayers, Player player
    ) {
        boolean syncedCasting = magicData.getSyncedData().isCasting();
        boolean apprenticeAllows = syncedCasting
                && !ApprenticeCodexGoetyIronRuntime.bypassesMagicManager(magicData);
        boolean goetyAllows = ApprenticeCodexGoetyIronRuntime.tickArcaneCast(magicData, player, syncedCasting);
        return apprenticeAllows && goetyAllows;
    }
}
