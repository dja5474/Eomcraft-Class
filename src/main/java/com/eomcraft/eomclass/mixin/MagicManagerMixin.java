package com.eomcraft.eomclass.mixin;

import com.eomcraft.eomclass.passive.IronsPassives;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 피의 계약: 지속 시전 주문이 마나가 바닥나도 체력으로 이어지게 한다. */
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.capabilities.magic.MagicManager", remap = false)
public abstract class MagicManagerMixin {
    @Redirect(method = "lambda$tick$0", remap = false, require = 0,
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/api/magic/MagicData;getMana()F", remap = false))
    private float eomcraft_class$bloodPact(MagicData data, boolean regen, Player player) {
        float mana = data.getMana();
        // 원본은 다음 두 번치 마나가 없으면 시전을 끝낸다.
        int cost = SpellRegistry.getSpell(data.getCastingSpellId()).getManaCost(data.getCastingSpellLevel()) * 2;
        return mana < cost && IronsPassives.canPayWithHealth(player, mana, cost) ? cost : mana;
    }
}
