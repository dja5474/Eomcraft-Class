package com.eomcraft.eomclass.mixin;

import com.eomcraft.eomclass.client.ShiftTooltip;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ShiftTooltip 이 설명을 읽는 동안만 Shift 를 누른 것으로 친다. */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    // refmap 없이 쓰려고 개발 환경 이름과 실제 게임(SRG) 이름을 둘 다 적는다.
    @Inject(method = {"hasShiftDown", "m_96638_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private static void eomcraft_class$forceShift(CallbackInfoReturnable<Boolean> cir) {
        if (ShiftTooltip.forced()) {
            cir.setReturnValue(true);
        }
    }
}
