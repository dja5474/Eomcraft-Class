package com.eomcraft.eomclass.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * 아이템에 마우스를 올리고 Shift 를 눌렀을 때 나오는 설명을 그대로 가져온다.
 * 실제 툴팁 과정을 거치므로 다른 모드의 수정, 번역, 설정 수치가 모두 반영된다.
 */
public final class ShiftTooltip {
    private ShiftTooltip() {
    }

    private static boolean forced;

    /** ScreenMixin 이 Screen.hasShiftDown() 에서 확인한다. */
    public static boolean forced() {
        return forced;
    }

    /** 첫 줄(아이템 이름)과 앞뒤 빈 줄은 뺀다. */
    public static List<Component> lines(ItemStack stack) {
        List<Component> lines;
        forced = true;
        try {
            lines = new ArrayList<>(stack.getTooltipLines(Minecraft.getInstance().player, TooltipFlag.Default.NORMAL));
        } finally {
            forced = false;
        }
        if (!lines.isEmpty()) {
            lines.remove(0);
        }
        while (!lines.isEmpty() && lines.get(0).getString().isBlank()) {
            lines.remove(0);
        }
        while (!lines.isEmpty() && lines.get(lines.size() - 1).getString().isBlank()) {
            lines.remove(lines.size() - 1);
        }
        return lines;
    }
}
