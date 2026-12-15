package com.eomcraft.eomclass.mixin;

import com.eomcraft.eomclass.passive.IronsPassives;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastResult;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 피의 계약: 마나 부족으로만 실패한 시전을 허락한다. 체력은 시전할 때 낸다. */
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.api.spells.AbstractSpell", remap = false)
public abstract class AbstractSpellMixin {
    @Inject(method = "canBeCastedBy", at = @At("RETURN"), cancellable = true, remap = false)
    private void eomcraft_class$bloodPact(int spellLevel, CastSource castSource, MagicData data, Player player, CallbackInfoReturnable<CastResult> cir) {
        CastResult result = cir.getReturnValue();
        if (!result.isSuccess() && result.message != null
                && result.message.getContents() instanceof TranslatableContents text && text.getKey().equals("ui.irons_spellbooks.cast_error_mana")
                && IronsPassives.canPayWithHealth(player, data.getMana(), ((AbstractSpell) (Object) this).getManaCost(spellLevel))) {
            cir.setReturnValue(new CastResult(CastResult.Type.SUCCESS));
        }
    }
}
