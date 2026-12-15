package com.eomcraft.eomclass.client;

import com.eomcraft.eomclass.client.screen.CoffeeUI;
import com.eomcraft.eomclass.config.ClassConfig;
import com.eomcraft.eomclass.data.ClassDefinition;
import com.eomcraft.eomclass.data.ItemSpec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * 화면 왼쪽의 스킬 칸. 지금은 내 직업의 액티브 스킬 아이콘만 그린다.
 * 스킬을 구현할 때 {@link #setCooldown} 으로 쿨타임 표시를 붙이면 된다.
 */
public final class SkillHud implements IGuiOverlay {
    public static final SkillHud INSTANCE = new SkillHud();

    private static final int SLOT = 22;
    private static final int GAP = 3;
    private static final int COMBAT_TICKS = 200;

    /** 스킬 순번 → {남은 틱, 전체 틱}. 나중에 스킬 코드가 채운다. */
    private static final Map<Integer, int[]> COOLDOWNS = new HashMap<>();
    private static final Map<String, ItemStack> ICON_CACHE = new HashMap<>();
    private static int lastCombatTick = -COMBAT_TICKS;

    private SkillHud() {
    }

    public static void setCooldown(int skillIndex, int remainingTicks, int totalTicks) {
        if (remainingTicks <= 0) {
            COOLDOWNS.remove(skillIndex);
        } else {
            COOLDOWNS.put(skillIndex, new int[]{remainingTicks, Math.max(remainingTicks, totalTicks)});
        }
    }

    public static void clientTick() {
        COOLDOWNS.replaceAll((k, v) -> new int[]{v[0] - 1, v[1]});
        COOLDOWNS.values().removeIf(v -> v[0] <= 0);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && (mc.player.hurtTime > 0 || mc.player.swinging)) {
            lastCombatTick = mc.player.tickCount;
        }
    }

    public static void reset() {
        COOLDOWNS.clear();
        ICON_CACHE.clear();
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClassConfig.SKILL_HUD_ENABLED.get() || mc.options.hideGui || mc.player == null || mc.player.isSpectator()) {
            return;
        }
        if (!ClassConfig.SKILL_HUD_ALWAYS_VISIBLE.get() && mc.player.tickCount - lastCombatTick > COMBAT_TICKS) {
            return;
        }
        ClassDefinition def = ClientClassState.currentClass();
        if (def == null) {
            return;
        }
        List<ClassDefinition.SkillInfo> active = def.skills.stream().filter(k -> !k.passive()).toList();
        if (active.isEmpty()) {
            return;
        }

        int total = active.size() * SLOT + (active.size() - 1) * GAP;
        int x = ClassConfig.SKILL_HUD_X.get();
        int y = screenHeight / 2 + ClassConfig.SKILL_HUD_Y.get() - total / 2;
        for (int i = 0; i < active.size(); i++) {
            ClassDefinition.SkillInfo k = active.get(i);
            int sy = y + i * (SLOT + GAP);
            CoffeeUI.panel(g, x, sy, SLOT, SLOT, CoffeeUI.RIM_DARK, CoffeeUI.PANEL_DARK);
            g.fill(x + 2, sy + SLOT - 3, x + SLOT - 2, sy + SLOT - 2, CoffeeUI.CARAMEL);
            ItemStack icon = icon(k);
            if (!icon.isEmpty()) {
                g.renderItem(icon, x + 3, sy + 3);
            }
            int[] cd = COOLDOWNS.get(i);
            if (cd != null) {
                int h = Math.round((SLOT - 4) * (cd[0] / (float) cd[1]));
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(x + 2, sy + SLOT - 2 - h, x + SLOT - 2, sy + SLOT - 2, 0xB0120508);
                String sec = Integer.toString((cd[0] + 19) / 20);
                g.drawString(mc.font, sec, x + SLOT / 2 - mc.font.width(sec) / 2, sy + 7, CoffeeUI.TITLE, true);
                g.pose().popPose();
            }
        }
    }

    private static ItemStack icon(ClassDefinition.SkillInfo k) {
        if (k.icon() == null) {
            return ItemStack.EMPTY;
        }
        return ICON_CACHE.computeIfAbsent(k.icon(), ItemSpec::parse);
    }
}
