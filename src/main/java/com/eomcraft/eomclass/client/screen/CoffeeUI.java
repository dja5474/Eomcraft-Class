package com.eomcraft.eomclass.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Dark Coffee 리소스팩(CoffeeGUI) 색으로 그리는 도구.
 * 짙은 적갈색 판, 1px 둥근 모서리, 밝은 테두리, 캐러멜 강조색.
 */
public final class CoffeeUI {
    private CoffeeUI() {
    }

    // CoffeeGUI 텍스처에서 뽑은 색
    public static final int OUTLINE = 0xFF2A0614;
    public static final int RIM = 0xFFB18469;
    public static final int RIM_DARK = 0xFF582E2B;
    public static final int PANEL = 0xFF451D21;
    public static final int PANEL_DARK = 0xFF39171B;
    public static final int SLOT = 0xFF693F35;
    public static final int SLOT_LIGHT = 0xFF815648;
    public static final int RECESS = 0xFF300C14;
    public static final int CARAMEL = 0xFFD39956;
    public static final int CARAMEL_LIGHT = 0xFFF1BA75;
    public static final int BG_TOP = 0xF41E0A0F;
    public static final int BG_BOTTOM = 0xF8120508;
    public static final int BG_SOLID = 0xFF1A080C;

    // 글자색 (목업 기준)
    public static final int TEXT = 0xFFE8D3B0;
    public static final int TITLE = 0xFFF1DFBF;
    public static final int MUTED = 0xFFB8946A;
    public static final int GOOD = 0xFF8FD16A;
    public static final int BAD = 0xFFEF7D68;
    public static final int STATS_TITLE = 0xFFD39B5C;
    public static final int PASSIVE_TITLE = 0xFFC4A0F0;
    public static final int PASSIVE_NAME = 0xFFE2CCFF;
    public static final int PASSIVE_DESC = 0xFFCDB898;
    public static final int GOLD = 0xFFFFD27A;
    public static final int DARK_TEXT = 0xFF2A0614;

    /** 1px 둥근 모서리 판: 외곽선 → 테두리 → 채움. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, int rim, int fill) {
        g.fill(x + 1, y, x + w - 1, y + h, OUTLINE);
        g.fill(x, y + 1, x + w, y + h - 1, OUTLINE);
        g.fill(x + 2, y + 1, x + w - 2, y + h - 1, rim);
        g.fill(x + 1, y + 2, x + w - 1, y + h - 2, rim);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, fill);
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        panel(g, x, y, w, h, RIM, PANEL);
    }

    /** 움푹 들어간 칸 (아이템 슬롯). */
    public static void slot(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, OUTLINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, SLOT);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, PANEL);
        g.fill(x + 1, y + 2, x + 2, y + h - 1, PANEL);
    }

    public enum ButtonStyle { PRIMARY, NORMAL, DISABLED }

    public static void button(GuiGraphics g, Font font, int x, int y, int w, int h, Component label,
                              ButtonStyle style, boolean hovered) {
        int rim;
        int fill;
        int text;
        boolean shadow;
        switch (style) {
            case PRIMARY -> {
                rim = hovered ? 0xFFFFE2B4 : CARAMEL_LIGHT;
                fill = hovered ? CARAMEL_LIGHT : CARAMEL;
                text = DARK_TEXT;
                shadow = false;
            }
            case NORMAL -> {
                rim = hovered ? RIM : RIM_DARK;
                fill = hovered ? PANEL : PANEL_DARK;
                text = hovered ? TITLE : TEXT;
                shadow = true;
            }
            default -> {
                rim = 0xFF4A2426;
                fill = 0xFF2E1015;
                text = MUTED;
                shadow = true;
            }
        }
        panel(g, x, y, w, h, rim, fill);
        int tw = font.width(label);
        g.drawString(font, label, x + (w - tw) / 2, y + (h - 8) / 2, text, shadow);
    }

    public static void centered(GuiGraphics g, Font font, Component text, int cx, int y, int color, boolean shadow) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, shadow);
    }

    public static void centered(GuiGraphics g, Font font, FormattedCharSequence text, int cx, int y, int color, boolean shadow) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, shadow);
    }

    /** 왼쪽/오른쪽 화살표 (픽셀). dir: -1 왼쪽, 1 오른쪽. */
    public static void arrow(GuiGraphics g, int cx, int cy, int dir, int color) {
        for (int i = 0; i < 5; i++) {
            int x = cx + (dir > 0 ? -2 + i : 2 - i);
            g.fill(x, cy - 4 + i, x + 2, cy - 4 + i + 1, color);
            g.fill(x, cy + 4 - i, x + 2, cy + 4 - i + 1, color);
        }
    }

    public static void scrollbar(GuiGraphics g, int x, int top, int viewH, int contentH, double scroll) {
        if (contentH <= viewH) {
            return;
        }
        int barH = Math.max(8, viewH * viewH / contentH);
        int barY = top + (int) ((viewH - barH) * (scroll / (contentH - viewH)));
        g.fill(x, top, x + 2, top + viewH, PANEL_DARK);
        g.fill(x, barY, x + 2, barY + barH, CARAMEL);
    }

    public static int withAlpha(int argb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255)));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static boolean inside(double mx, double my, double x, double y, double w, double h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
