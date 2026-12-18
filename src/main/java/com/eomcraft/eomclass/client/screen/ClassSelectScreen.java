package com.eomcraft.eomclass.client.screen;

import static com.eomcraft.eomclass.client.screen.CoffeeUI.*;

import com.eomcraft.eomclass.client.ClientClassState;
import com.eomcraft.eomclass.client.PreviewPlayer;
import com.eomcraft.eomclass.config.ClassConfig;
import com.eomcraft.eomclass.data.ClassDefinition;
import com.eomcraft.eomclass.network.Network;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * 직업 선택 화면. 목업 "직업 선택 UI" 를 Dark Coffee 색으로 옮겼다.
 * 위: 제목 + "1 / N", 가운데: 카드 캐러셀 (가운데 카드에 시작 장비를 입은 내 캐릭터),
 * 아래: 능력치 변화 / 패시브 칸, 선택 버튼.
 * 선택하면 반지 선택 화면으로 넘어가고, 확인은 거기서 한 번에 한다. 반지를 고를 필요가 없을 때만 여기서 확인 창을 띄운다.
 */
public class ClassSelectScreen extends Screen {
    private List<ClassDefinition> classes = List.of();
    private final Map<String, PreviewPlayer> previews = new HashMap<>();
    private final Map<String, List<ItemStack>> kits = new HashMap<>();
    private final Map<String, ItemStack> icons = new HashMap<>();

    private static int rememberedTarget = -1;
    @Nullable
    private final String startId; // 처음에 보여 줄 직업
    private boolean initialised;
    private int target;           // 끝없이 늘어나는 인덱스 (나머지 연산으로 직업 결정)
    private float visual;         // 화면에 그려지는 위치 (target 을 따라감)
    private int slideDir = 1;
    private long changedAt = -1;  // 마지막으로 넘긴 시각 (ms)
    private long lastFrame;

    private boolean dialogOpen;
    private long dialogAt;
    @Nullable
    private String pendingId;     // 서버 응답을 기다리는 직업
    private long confirmedAt = -1;

    private double statsScroll;
    private double passivesScroll;
    private int statsContentH;
    private int passivesContentH;

    private final boolean browse;

    // 배치 (init 에서 계산)
    private int ts;
    private int titleY;
    private int counterY;
    private int carTop;
    private int cardW;
    private int cardH;
    private int headerH;
    private int panelY;
    private int panelH;
    private int panelW;
    private int statsX;
    private int passivesX;
    private int btnY;
    private int btnH;

    public ClassSelectScreen() {
        this(null);
    }

    /** 반지 선택에서 돌아올 때: 보던 직업을 다시 보여 준다. */
    public ClassSelectScreen(@Nullable String startId) {
        this(startId, false);
    }

    /** browse: /eomclass 로 연 구경용 화면. 맨 위 제목과 맨 아래 선택 버튼을 그리지 않는다. */
    public ClassSelectScreen(@Nullable String startId, boolean browse) {
        super(Component.translatable("eomcraft_class.screen.title"));
        this.startId = startId;
        this.browse = browse;
    }

    /** 구경 모드. 직업을 반드시 골라야 하는 상태가 되면 선택 버튼을 다시 보여 준다. */
    private boolean browsing() {
        return browse && !ClientClassState.mustChoose();
    }

    // ------------------------------------------------------------------ 수명

    @Override
    protected void init() {
        reloadClasses();
        if (!initialised) {
            initialised = true;
            String cur = startId != null ? startId : ClientClassState.current();
            if (cur.isEmpty() && rememberedTarget >= 0 && !classes.isEmpty()) {
                // 일시 정지 메뉴에 다녀와도 보던 직업 그대로
                target = Math.floorMod(rememberedTarget, classes.size());
            }
            for (int i = 0; i < classes.size(); i++) {
                if (classes.get(i).id.equals(cur)) {
                    target = i;
                }
            }
            visual = target;
            lastFrame = Util.getMillis();
        }
        layout();
    }

    private void reloadClasses() {
        classes = ClientClassState.selectable();
        previews.clear();
        kits.clear();
        icons.clear();
        Minecraft mc = Minecraft.getInstance();
        for (ClassDefinition d : classes) {
            icons.put(d.id, d.iconStack());
            List<ItemStack> kit = new ArrayList<>();
            ItemStack main = d.mainHandStack();
            ItemStack off = d.offHandStack();
            if (!main.isEmpty()) {
                kit.add(main);
            }
            if (!off.isEmpty()) {
                kit.add(off);
            }
            kit.addAll(d.armorStacks());
            d.slots.stream().map(ClassDefinition.SlotEntry::stack).filter(st -> !st.isEmpty()).forEach(kit::add);
            kit.addAll(d.itemStacks());
            kits.put(d.id, kit);
            if (mc.level != null && mc.player != null && ClassConfig.PLAYER_PREVIEW.get()) {
                try {
                    previews.put(d.id, new PreviewPlayer(mc.level, d));
                } catch (Exception ignored) {
                    // 미리보기 실패해도 메뉴는 열려야 한다
                }
            }
        }
        if (!classes.isEmpty()) {
            target = Math.floorMod(target, classes.size());
            visual = target;
        }
    }

    private void layout() {
        ts = (width >= 520 && height >= 330) ? 2 : 1;
        boolean b = browsing();
        titleY = 8;
        counterY = b ? 10 : titleY + 9 * ts + 4;
        carTop = counterY + 9 + 7;
        btnH = 20;
        // 구경 모드에서는 선택 버튼 자리를 비우고 패널을 아래로 내린다.
        btnY = b ? height - 2 : height - 8 - btnH;
        panelH = Mth.clamp((int) (height * 0.24), 58, 116);
        panelY = btnY - 6 - panelH;
        cardH = Math.max(70, panelY - 8 - carTop);
        cardW = Math.max(56, Math.min((int) (cardH * 0.63), (int) ((width - 64) / 3.3)));
        headerH = cardW >= 150 ? 30 : 22;
        int gap = 10;
        panelW = Math.min(240, (width - 24 - gap) / 2);
        statsX = width / 2 - gap / 2 - panelW;
        passivesX = width / 2 + gap / 2;
    }

    public void onClassesChanged() {
        String keep = current() == null ? null : current().id;
        reloadClasses();
        for (int i = 0; i < classes.size(); i++) {
            if (classes.get(i).id.equals(keep)) {
                target = i;
                visual = i;
            }
        }
    }

    public void onStateChanged() {
        if (browse) {
            layout(); // 구경 모드가 풀리면 (직업이 지워짐) 선택 버튼 자리를 다시 만든다
        }
        if (pendingId != null) {
            if (pendingId.equals(ClientClassState.current())) {
                confirmedAt = Util.getMillis();
                play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.5f);
            }
            pendingId = null;
        }
    }

    @Override
    public void tick() {
        // 선택이 끝나고 잠깐 "선택 완료" 를 보여 준 뒤 반지 선택으로 넘어가거나 닫는다.
        if (confirmedAt >= 0 && Util.getMillis() - confirmedAt > 900 && !ClientClassState.mustChoose()) {
            if (ClientClassState.mustChooseRing()) {
                Minecraft.getInstance().setScreen(new RingSelectScreen());
            } else {
                onClose();
            }
        }
    }

    @Override
    public void removed() {
        previews.clear();
        rememberedTarget = target;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !ClientClassState.mustChoose();
    }

    // ------------------------------------------------------------------ 상태 헬퍼

    private int n() {
        return classes.size();
    }

    @Nullable
    private ClassDefinition current() {
        return classes.isEmpty() ? null : classes.get(Math.floorMod(target, n()));
    }

    private boolean reduceMotion() {
        return ClassConfig.REDUCE_MOTION.get();
    }

    private void go(int delta) {
        if (n() <= 1 || delta == 0) {
            return;
        }
        target += delta;
        slideDir = delta > 0 ? 1 : -1;
        changedAt = Util.getMillis();
        statsScroll = 0;
        passivesScroll = 0;
        if (reduceMotion()) {
            visual = target;
        }
        play(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.5f);
    }

    private void play(SoundEvent sound, float pitch, float volume) {
        float v = (float) (volume * ClassConfig.SOUND_VOLUME.get());
        if (v > 0.001f) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, v));
        }
    }

    private enum PickState { PICK, CURRENT, WAITING, DONE, LOCKED }

    private PickState pickState() {
        ClassDefinition def = current();
        if (def == null) {
            return PickState.LOCKED;
        }
        if (confirmedAt >= 0) {
            return PickState.DONE;
        }
        if (pendingId != null) {
            return PickState.WAITING;
        }
        if (def.id.equals(ClientClassState.current())) {
            return PickState.CURRENT;
        }
        return ClientClassState.canChoose() ? PickState.PICK : PickState.LOCKED;
    }

    private Component pickLabel() {
        ClassDefinition def = current();
        return switch (pickState()) {
            case PICK -> Component.translatable("eomcraft_class.screen.pick");
            case CURRENT, DONE -> Component.translatable("eomcraft_class.screen.picked", def.name);
            case WAITING -> Component.literal("...");
            case LOCKED -> Component.translatable("eomcraft_class.screen.locked");
        };
    }

    private int pickW() {
        return Math.max(100, font.width(pickLabel()) + 32);
    }

    /** 선택 버튼. */
    private void pick() {
        ClassDefinition def = current();
        if (def == null || pickState() != PickState.PICK) {
            return;
        }
        play(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.6f);
        if (ClientClassState.ringNext()) {
            Minecraft.getInstance().setScreen(new RingSelectScreen(def));
        } else {
            dialogOpen = true;
            dialogAt = Util.getMillis();
        }
    }

    private void accept() {
        ClassDefinition def = current();
        dialogOpen = false;
        if (def == null || pickState() != PickState.PICK) {
            return;
        }
        pendingId = def.id;
        Network.toServer(new Network.Choose(def.id, ""));
    }

    // ------------------------------------------------------------------ 그리기

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (reduceMotion()) {
            visual = target;
        } else {
            visual += (target - visual) * (1f - (float) Math.exp(-dt * 12f));
            if (Math.abs(target - visual) < 0.001f) {
                visual = target;
            }
        }

        g.fillGradient(0, 0, width, height, BG_TOP, BG_BOTTOM);

        boolean blockHover = dialogOpen;
        int mx = blockHover ? -1000 : mouseX;
        int my = blockHover ? -1000 : mouseY;

        renderHeader(g);
        if (classes.isEmpty()) {
            centered(g, font, Component.translatable("eomcraft_class.screen.empty"), width / 2, height / 2 - 4, MUTED, true);
            renderCloseButton(g, mx, my);
            return;
        }

        renderCarousel(g, mx, my, now);
        renderPanels(g, mx, my, now);

        if (!browsing()) {
            int pw = pickW();
            int px = width / 2 - pw / 2;
            PickState ps = pickState();
            ButtonStyle style = ps == PickState.PICK ? ButtonStyle.PRIMARY : ButtonStyle.DISABLED;
            button(g, font, px, btnY, pw, btnH, pickLabel(), style, inside(mx, my, px, btnY, pw, btnH));
        }
        renderCloseButton(g, mx, my);

        if (dialogOpen) {
            renderDialog(g, mouseX, mouseY, now);
        } else {
            renderTooltips(g, mx, my);
        }
    }

    private void renderHeader(GuiGraphics g) {
        if (!browsing()) {
            Component title = Component.translatable("eomcraft_class.screen.title");
            g.pose().pushPose();
            g.pose().translate(width / 2f, titleY, 0);
            g.pose().scale(ts, ts, 1);
            centered(g, font, title, 0, 0, TITLE, true);
            g.pose().popPose();
        }
        if (!classes.isEmpty()) {
            String counter = (Math.floorMod(target, n()) + 1) + " / " + n();
            int off = slideOffset(Util.getMillis());
            centered(g, font, Component.literal(counter), width / 2 + off, counterY, MUTED, true);
        }
    }

    private void renderCloseButton(GuiGraphics g, int mx, int my) {
        if (ClientClassState.mustChoose()) {
            return;
        }
        int s = 16;
        int x = width - s - 6;
        int y = 6;
        button(g, font, x, y, s, s, Component.literal("×"), ButtonStyle.NORMAL, inside(mx, my, x, y, s, s));
    }

    /** 패널·카운터가 옆에서 밀려 들어오는 양 (목업의 inR/inL). */
    private int slideOffset(long now) {
        if (changedAt < 0 || reduceMotion()) {
            return 0;
        }
        float p = Math.min(1f, (now - changedAt) / 400f);
        float e = 1f - (float) Math.pow(1f - p, 3);
        return Math.round((1f - e) * 24f * slideDir);
    }

    private float cardOffset(int i) {
        float off = i - visual;
        int n = n();
        off = ((off % n) + n) % n;
        if (off > n / 2f) {
            off -= n;
        }
        return off;
    }

    private float cardScale(float off) {
        float a = Math.min(1f, Math.abs(off));
        return Mth.lerp(a, 1f, 0.78f);
    }

    private int cardCenterX(float off) {
        return Math.round(width / 2f + off * cardW * 1.2f);
    }

    private void renderCarousel(GuiGraphics g, int mx, int my, long now) {
        // 먼 카드부터 그려서 가운데 카드가 위에 오게
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n(); i++) {
            if (Math.abs(cardOffset(i)) < 1.6f) {
                order.add(i);
            }
        }
        order.sort(Comparator.comparingDouble(i -> -Math.abs(cardOffset(i))));
        for (int i : order) {
            renderCard(g, classes.get(i), cardOffset(i), mx, my, now);
        }

        if (n() > 1) {
            int navS = 20;
            int sideHalf = Math.round(cardW * 0.78f / 2f);
            int leftX = Math.max(4, cardCenterX(-1) - sideHalf - 8 - navS);
            int rightX = Math.min(width - 4 - navS, cardCenterX(1) + sideHalf + 8);
            int ny = carTop + cardH / 2 - navS / 2;
            navButton(g, leftX, ny, navS, -1, mx, my);
            navButton(g, rightX, ny, navS, 1, mx, my);
        }
    }

    private void navButton(GuiGraphics g, int x, int y, int s, int dir, int mx, int my) {
        boolean hov = inside(mx, my, x, y, s, s);
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        panel(g, x, y, s, s, hov ? RIM : RIM_DARK, hov ? PANEL : PANEL_DARK);
        arrow(g, x + s / 2 - (dir > 0 ? 0 : 1), y + s / 2, dir, hov ? CARAMEL_LIGHT : TITLE);
        g.pose().popPose();
    }

    private void renderCard(GuiGraphics g, ClassDefinition def, float off, int mx, int my, long now) {
        boolean center = Math.abs(off) < 0.5f;
        float s = cardScale(off);
        if (center && changedAt >= 0 && !reduceMotion()) {
            s *= popScale(now);
        }
        int cx = cardCenterX(off);
        int cy = carTop + cardH / 2;

        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(s, s, 1);
        g.pose().translate(-cardW / 2f, -cardH / 2f, 0);

        panel(g, 0, 0, cardW, cardH, center ? CARAMEL : RIM, PANEL);

        // 머리: 아이콘 칸 + 직업 이름
        g.fill(2, 2, cardW - 2, headerH, PANEL_DARK);
        g.fill(2, headerH, cardW - 2, headerH + 1, OUTLINE);
        g.fill(2, headerH + 1, cardW - 2, headerH + 2, CARAMEL);
        int slotS = headerH - 6;
        int slotX = 5;
        int slotY = 3 + (headerH - 2 - slotS) / 2;
        slot(g, slotX, slotY, slotS, slotS);
        float itemScale = (slotS - 2) / 16f;
        g.pose().pushPose();
        g.pose().translate(slotX + 1, slotY + 1, 0);
        g.pose().scale(itemScale, itemScale, 1);
        g.renderItem(icons.get(def.id), 0, 0);
        g.pose().popPose();

        int nameScale = headerH >= 30 ? 2 : 1;
        int nameX = slotX + slotS + 5;
        int maxNameW = (cardW - nameX - 4) / nameScale;
        String name = def.name.getString();
        Component shown = font.width(name) > maxNameW
                ? Component.literal(font.plainSubstrByWidth(name, maxNameW - font.width("…")) + "…").withStyle(def.name.getStyle())
                : def.name;
        g.pose().pushPose();
        g.pose().translate(nameX, 2 + (headerH - 2 - 8 * nameScale) / 2f, 0);
        g.pose().scale(nameScale, nameScale, 1);
        g.drawString(font, shown, 0, 0, TITLE, true);
        g.pose().popPose();

        // 몸통: 시작 장비를 입은 내 캐릭터
        int bodyTop = headerH + 4;
        int bodyBottom = cardH - 4;
        List<ItemStack> kit = kits.getOrDefault(def.id, List.of());
        int stripH = center && !kit.isEmpty() && cardH > 110 ? 20 : 0;
        g.fill(4, bodyTop, cardW - 4, bodyBottom, RECESS);
        int figureBottom = bodyBottom - stripH;
        PreviewPlayer preview = previews.get(def.id);
        int bodyH = figureBottom - bodyTop;
        if (preview != null) {
            int scale = Math.max(8, (int) (bodyH / 2.35f));
            float bob = center && !reduceMotion() ? (float) Math.sin(now / 2400.0 * Math.PI * 2) * 2f : 0f;
            int footY = figureBottom - Math.max(4, bodyH / 14);
            float angX;
            float angY;
            if (center) {
                float screenX = cx;
                float eyeY = cy - cardH / 2f + footY - scale * 1.6f;
                angX = (float) Math.atan((screenX - mx) / 40f);
                angY = (float) Math.atan((eyeY - my) / 40f);
                if (mx < -500) {
                    angX = 0;
                    angY = 0;
                }
            } else {
                angX = off < 0 ? -0.55f : 0.55f;
                angY = 0f;
            }
            g.enableScissor(screenX(cx, s, 4), screenY(cy, s, bodyTop), screenX(cx, s, cardW - 4), screenY(cy, s, figureBottom));
            g.pose().pushPose();
            g.pose().translate(0, bob, 0);
            InventoryScreen.renderEntityInInventoryFollowsAngle(g, cardW / 2, footY, scale, angX, angY, preview);
            g.pose().popPose();
            g.disableScissor();
        } else {
            // 미리보기를 끄면 아이콘을 크게
            float big = Math.max(1f, Math.min(cardW - 16, bodyH - 16) / 16f);
            g.pose().pushPose();
            g.pose().translate(cardW / 2f - 8 * big, bodyTop + bodyH / 2f - 8 * big, 0);
            g.pose().scale(big, big, 1);
            g.renderItem(icons.get(def.id), 0, 0);
            g.pose().popPose();
        }

        // 가운데 카드: 시작 장비 줄
        if (stripH > 0) {
            int per = 18;
            int max = Math.max(1, (cardW - 10) / per);
            int count = Math.min(max, kit.size());
            int sx = cardW / 2 - count * per / 2;
            int sy = bodyBottom - stripH + 1;
            g.fill(4, sy - 1, cardW - 4, sy, OUTLINE);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            for (int k = 0; k < count; k++) {
                ItemStack st = kit.get(k);
                g.renderItem(st, sx + k * per + 1, sy + 1);
                g.renderItemDecorations(font, st, sx + k * per + 1, sy + 1);
            }
            g.pose().popPose();
        }

        // 옆 카드는 어둡게 (목업: 반투명 + 회색조)
        float a = Math.abs(off);
        float dim = a <= 1f ? a * 0.55f : 0.55f + (a - 1f) * 0.9f;
        if (dim > 0.01f) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 350);
            int c = withAlpha(BG_SOLID, Math.min(1f, dim));
            g.fill(1, 0, cardW - 1, cardH, c);
            g.fill(0, 1, 1, cardH - 1, c);
            g.fill(cardW - 1, 1, cardW, cardH - 1, c);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    private int screenX(int cx, float s, float localX) {
        return Math.round(cx + (localX - cardW / 2f) * s);
    }

    private int screenY(int cy, float s, float localY) {
        return Math.round(cy + (localY - cardH / 2f) * s);
    }

    /** 목업의 pop: 0.9 → 1.04 → 1.0 (0.5초). */
    private float popScale(long now) {
        float p = (now - changedAt) / 500f;
        if (p >= 1f) {
            return 1f;
        }
        if (p < 0.6f) {
            float e = 1f - (float) Math.pow(1f - p / 0.6f, 3);
            return Mth.lerp(e, 0.9f, 1.04f);
        }
        return Mth.lerp((p - 0.6f) / 0.4f, 1.04f, 1f);
    }

    // ------------------------------------------------------------------ 아래 칸

    private void renderPanels(GuiGraphics g, int mx, int my, long now) {
        ClassDefinition def = current();
        if (def == null) {
            return;
        }
        int off = slideOffset(now);
        boolean exact = Screen.hasShiftDown() && !def.attributes.isEmpty();

        // 능력치 변화
        int x = statsX + off;
        panel(g, x, panelY, panelW, panelH);
        g.drawString(font, Component.translatable("eomcraft_class.screen.stats"), x + 7, panelY + 6, STATS_TITLE, true);
        if (!def.attributes.isEmpty()) {
            Component hint = Component.translatable(exact ? "eomcraft_class.screen.exact" : "eomcraft_class.screen.shift");
            g.drawString(font, hint, x + panelW - 7 - font.width(hint), panelY + 6, MUTED, false);
        }
        List<ClassDefinition.StatLine> lines = exact ? def.exactStats() : def.displayStats();
        int top = panelY + 18;
        int viewH = panelH - 18 - 5;
        g.enableScissor(x + 3, top, x + panelW - 3, top + viewH);
        int y = top - (int) statsScroll;
        int w = panelW - 14;
        if (lines.isEmpty()) {
            g.drawString(font, Component.translatable("eomcraft_class.screen.no_stats"), x + 7, y, MUTED, false);
            y += 10;
        }
        for (ClassDefinition.StatLine line : lines) {
            int color = line.good() == null ? TEXT : line.good() ? GOOD : BAD;
            if (line.value().getString().isEmpty()) {
                for (FormattedCharSequence seq : font.split(line.label(), w)) {
                    g.drawString(font, seq, x + 7, y, TEXT, false);
                    y += 10;
                }
            } else {
                int vw = font.width(line.value());
                g.drawString(font, line.value(), x + 7 + w - vw, y, color, true);
                List<FormattedCharSequence> label = font.split(line.label(), Math.max(20, w - vw - 6));
                for (FormattedCharSequence seq : label) {
                    g.drawString(font, seq, x + 7, y, TEXT, false);
                    y += 10;
                }
            }
        }
        statsContentH = y + (int) statsScroll - top;
        g.disableScissor();
        scrollbar(g, x + panelW - 5, top, viewH, statsContentH, statsScroll);

        // 패시브
        x = passivesX + off;
        panel(g, x, panelY, panelW, panelH);
        g.drawString(font, Component.translatable("eomcraft_class.screen.passives"), x + 7, panelY + 6, PASSIVE_TITLE, true);
        g.enableScissor(x + 3, top, x + panelW - 3, top + viewH);
        y = top - (int) passivesScroll;
        if (def.passiveInfos.isEmpty()) {
            g.drawString(font, Component.translatable("eomcraft_class.screen.no_passives"), x + 7, y, MUTED, false);
            y += 10;
        }
        for (ClassDefinition.PassiveInfo k : def.passiveInfos) {
            y = renderPassive(g, k, x + 7, y, panelW - 14) + 4;
        }
        passivesContentH = y + (int) passivesScroll - top;
        g.disableScissor();
        scrollbar(g, x + panelW - 5, top, viewH, passivesContentH, passivesScroll);
    }

    /** 패시브 한 줄: [아이콘] 이름 ......... 패시브/단점, 아래에 설명. 다음 y 를 돌려준다. */
    private int renderPassive(GuiGraphics g, ClassDefinition.PassiveInfo k, int x, int y, int w) {
        ItemStack icon = k.icon() == null ? ItemStack.EMPTY : com.eomcraft.eomclass.data.ItemSpec.parse(k.icon());
        int textX = x;
        if (!icon.isEmpty()) {
            slot(g, x, y, 18, 18);
            g.renderItem(icon, x + 1, y + 1);
            textX = x + 22;
        }
        Component tag = passiveTag(k);
        int tagW = font.width(tag);
        int nameColor = k.drawback() ? BAD : PASSIVE_NAME;
        Component name = k.name().copy().withStyle(ChatFormatting.BOLD);
        int nameMax = x + w - tagW - 6 - textX;
        String nameText = name.getString();
        if (font.width(name) > nameMax) {
            g.drawString(font, font.plainSubstrByWidth(nameText, Math.max(10, nameMax - 6)) + "…", textX, y + 1, nameColor, true);
        } else {
            g.drawString(font, name, textX, y + 1, nameColor, true);
        }
        g.drawString(font, tag, x + w - tagW, y + 1, MUTED, false);
        int yy = y + 11;
        for (FormattedCharSequence seq : font.split(k.description(), Math.max(20, x + w - textX))) {
            g.drawString(font, seq, textX, yy, PASSIVE_DESC, false);
            yy += 9;
        }
        return Math.max(yy, icon.isEmpty() ? yy : y + 18);
    }

    private Component passiveTag(ClassDefinition.PassiveInfo k) {
        if (k.drawback()) {
            return Component.translatable("eomcraft_class.passive.drawback");
        }
        return Component.translatable("eomcraft_class.passive.tag");
    }

    public static Component formatTicks(int ticks) {
        int sec = Math.round(ticks / 20f);
        int m = sec / 60;
        int s = sec % 60;
        if (m > 0 && s > 0) {
            return Component.translatable("eomcraft_class.time.min_sec", m, s);
        }
        if (m > 0) {
            return Component.translatable("eomcraft_class.time.min", m);
        }
        return Component.translatable("eomcraft_class.time.sec", s);
    }

    // ------------------------------------------------------------------ 확인 창

    private int dlgW() {
        return Math.min(260, width - 20);
    }

    private int dlgH() {
        int h = 12 + 28 + 8 + font.split(Component.translatable("eomcraft_class.dialog.title"), dlgW() - 24).size() * 10 + 6 + 9 * ts + 8;
        if (!ClientClassState.current().isEmpty()) {
            h += 12;
        }
        return h + 20 + 12;
    }

    private void renderDialog(GuiGraphics g, int mx, int my, long now) {
        ClassDefinition def = current();
        if (def == null) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 600);
        float p = reduceMotion() ? 1f : Math.min(1f, (now - dialogAt) / 220f);
        g.fill(0, 0, width, height, withAlpha(0xFF080503, 0.62f * p));

        int w = dlgW();
        int h = dlgH();
        int x = width / 2 - w / 2;
        int y = height / 2 - h / 2;
        float e = 1f - (float) Math.pow(1f - p, 3);
        float sc = Mth.lerp(e, 0.85f, 1f);
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 2f, 0);
        g.pose().scale(sc, sc, 1);
        g.pose().translate(-width / 2f, -height / 2f, 0);

        panel(g, x, y, w, h);
        int cy = y + 12;
        slot(g, width / 2 - 14, cy, 28, 28);
        g.pose().pushPose();
        g.pose().translate(width / 2f - 12, cy + 2, 0);
        g.pose().scale(1.5f, 1.5f, 1);
        g.renderItem(icons.get(def.id), 0, 0);
        g.pose().popPose();
        cy += 28 + 8;
        for (FormattedCharSequence seq : font.split(Component.translatable("eomcraft_class.dialog.title"), w - 24)) {
            centered(g, font, seq, width / 2, cy, TITLE, true);
            cy += 10;
        }
        cy += 6;
        g.pose().pushPose();
        g.pose().translate(width / 2f, cy, 0);
        g.pose().scale(ts, ts, 1);
        centered(g, font, def.name, 0, 0, GOLD, true);
        g.pose().popPose();
        cy += 9 * ts + 8;
        if (!ClientClassState.current().isEmpty()) {
            centered(g, font, Component.translatable("eomcraft_class.dialog.change_warning"), width / 2, cy, BAD, false);
            cy += 12;
        }
        int bw = 70;
        int yesX = width / 2 - bw - 5;
        int noX = width / 2 + 5;
        button(g, font, yesX, cy, bw, 20, Component.translatable("eomcraft_class.dialog.yes"), ButtonStyle.PRIMARY, inside(mx, my, yesX, cy, bw, 20));
        button(g, font, noX, cy, bw, 20, Component.translatable("eomcraft_class.dialog.no"), ButtonStyle.NORMAL, inside(mx, my, noX, cy, bw, 20));
        g.pose().popPose();
        g.pose().popPose();
    }

    private int dialogButtonsY() {
        return height / 2 - dlgH() / 2 + dlgH() - 12 - 20;
    }

    // ------------------------------------------------------------------ 툴팁

    private void renderTooltips(GuiGraphics g, int mx, int my) {
        ClassDefinition def = current();
        if (def == null) {
            return;
        }
        int cx = cardCenterX(0);
        int left = cx - cardW / 2;
        // 가운데 카드 머리 → 설명
        if (inside(mx, my, left, carTop, cardW, headerH)) {
            List<Component> tip = new ArrayList<>();
            tip.add(def.name.copy().withStyle(ChatFormatting.GOLD));
            if (!def.description.getString().isEmpty()) {
                tip.add(def.description.copy().withStyle(ChatFormatting.GRAY));
            }
            List<FormattedCharSequence> wrapped = new ArrayList<>();
            for (Component c : tip) {
                wrapped.addAll(font.split(c, 200));
            }
            g.renderTooltip(font, wrapped, mx, my);
            return;
        }
        // 시작 장비 줄
        List<ItemStack> kit = kits.getOrDefault(def.id, List.of());
        if (!kit.isEmpty() && cardH > 110) {
            int per = 18;
            int count = Math.min(Math.max(1, (cardW - 10) / per), kit.size());
            int sx = cx - count * per / 2;
            int sy = carTop + cardH - 4 - 20 + 1;
            for (int k = 0; k < count; k++) {
                if (inside(mx, my, sx + k * per, sy, per, per)) {
                    g.renderTooltip(font, kit.get(k), mx, my);
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------ 입력

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) {
            return super.mouseClicked(mx, my, button);
        }
        if (dialogOpen) {
            int by = dialogButtonsY();
            int bw = 70;
            if (inside(mx, my, width / 2 - bw - 5, by, bw, 20)) {
                accept();
            } else if (inside(mx, my, width / 2 + 5, by, bw, 20)) {
                dialogOpen = false;
                play(SoundEvents.UI_BUTTON_CLICK.value(), 0.8f, 0.5f);
            }
            return true;
        }
        if (!ClientClassState.mustChoose() && inside(mx, my, width - 22, 6, 16, 16)) {
            onClose();
            return true;
        }
        if (classes.isEmpty()) {
            return true;
        }
        // 선택 버튼
        int pw = pickW();
        if (!browsing() && inside(mx, my, width / 2 - pw / 2, btnY, pw, btnH)) {
            pick();
            return true;
        }
        // 화살표
        if (n() > 1) {
            int navS = 20;
            int sideHalf = Math.round(cardW * 0.78f / 2f);
            int leftX = Math.max(4, cardCenterX(-1) - sideHalf - 8 - navS);
            int rightX = Math.min(width - 4 - navS, cardCenterX(1) + sideHalf + 8);
            int ny = carTop + cardH / 2 - navS / 2;
            if (inside(mx, my, leftX, ny, navS, navS)) {
                go(-1);
                return true;
            }
            if (inside(mx, my, rightX, ny, navS, navS)) {
                go(1);
                return true;
            }
            // 옆 카드를 누르면 그쪽으로
            for (int d : new int[]{-1, 1}) {
                float s = 0.78f;
                int cx = cardCenterX(d);
                if (inside(mx, my, cx - cardW * s / 2, carTop + cardH / 2f - cardH * s / 2, cardW * s, cardH * s)) {
                    go(d);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (dialogOpen || classes.isEmpty()) {
            return true;
        }
        int viewH = panelH - 18 - 5;
        if (inside(mx, my, statsX, panelY, panelW, panelH)) {
            statsScroll = Mth.clamp(statsScroll - delta * 10, 0, Math.max(0, statsContentH - viewH));
            return true;
        }
        if (inside(mx, my, passivesX, panelY, panelW, panelH)) {
            passivesScroll = Mth.clamp(passivesScroll - delta * 10, 0, Math.max(0, passivesContentH - viewH));
            return true;
        }
        if (my >= carTop && my < carTop + cardH) {
            go(delta > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == InputConstants.KEY_ESCAPE) {
            if (dialogOpen) {
                dialogOpen = false;
            } else if (ClientClassState.mustChoose()) {
                // 직업을 고르기 전에는 닫을 수 없다. 게임 메뉴만 열어 준다 (닫으면 다시 이 화면).
                Minecraft.getInstance().setScreen(new PauseScreen(true));
            } else {
                onClose();
            }
            return true;
        }
        if (dialogOpen) {
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
                accept();
            }
            return true;
        }
        if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_A) {
            go(-1);
            return true;
        }
        if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_D) {
            go(1);
            return true;
        }
        if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE)
                && !browsing() && pickState() == PickState.PICK) {
            pick();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
