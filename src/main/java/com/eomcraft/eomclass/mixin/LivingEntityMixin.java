package com.eomcraft.eomclass.mixin;

import com.eomcraft.eomclass.passive.PassiveEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 기절한 동안 AI 와 입력을 멈춘다. 중력과 넉백은 그대로. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = {"isImmobile", "m_6107_"}, at = @At("RETURN"), cancellable = true, remap = false)
    private void eomcraft_class$stun(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && ((LivingEntity) (Object) this).hasEffect(PassiveEffects.STUN.get())) {
            cir.setReturnValue(true);
        }
    }
}
