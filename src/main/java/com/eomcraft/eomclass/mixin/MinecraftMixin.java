package com.eomcraft.eomclass.mixin;

import com.eomcraft.eomclass.client.ClientPassives;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 정찰병의 위험 감지. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = {"shouldEntityAppearGlowing", "m_91314_"}, at = @At("RETURN"), cancellable = true, remap = false)
    private void eomcraft_class$dangerSense(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && ClientPassives.senses(entity)) {
            cir.setReturnValue(true);
        }
    }
}
