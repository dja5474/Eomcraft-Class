package com.eomcraft.eomclass.mixin;

import com.eomcraft.eomclass.data.Passive;
import com.eomcraft.eomclass.passive.Passives;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 피의 계약: 지팡이 우클릭이 마나 부족으로 클라이언트에서 먼저 막히지 않게 한다. 판정은 서버가 한다. */
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.item.CastingItem", remap = false)
public abstract class CastingItemMixin {
    @Redirect(method = {"use", "m_7203_"}, remap = false, require = 0,
            at = @At(value = "INVOKE", target = "Lio/redspace/ironsspellbooks/player/ClientMagicData;getPlayerMana()I", remap = false))
    private int eomcraft_class$bloodPact() {
        return Passives.find(Minecraft.getInstance().player, Passive.BLOOD_PACT) != null ? Integer.MAX_VALUE : ClientMagicData.getPlayerMana();
    }
}
