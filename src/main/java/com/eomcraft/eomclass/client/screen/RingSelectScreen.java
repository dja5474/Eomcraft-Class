package com.eomcraft.eomclass.client.screen;

import static com.eomcraft.eomclass.client.screen.CoffeeUI.*;

import com.eomcraft.eomclass.client.ClientClassState;
import com.eomcraft.eomclass.client.ShiftTooltip;
import com.eomcraft.eomclass.config.ClassConfig;
import com.eomcraft.eomclass.data.ClassDefinition;
import com.eomcraft.eomclass.data.RingOption;
import com.eomcraft.eomclass.network.Network;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * 직업을 고른 뒤 나오는 반지 선택 화면.
 * 카드를 누르면 그 카드가 빠르게 커지면서 설명 창이 된다.
 * 반지를 고르면 직업과 반지를 함께 확인하고, 그때 서버로 보낸다.
 */
public class RingSelectScreen extends Screen {
    private static final float OPEN_SECONDS = 0.20f;
    private static final float CLOSE_SECONDS = 0.13f;
    private static final int HEADER_H = 34;
    private static final int FOOTER_H = 32;
    private static final int BUTTON_W = 80;
    private static final int LINE_H = 10;
    private static final int DESC_BG = 0xFF120508;

    private record Rect(float x, float y, float w, float h) {
        boolean has(double mx, double my) {
            return inside(mx, my, x, y, w, h);
        }

        static Rect lerp(float t, Rect a, Rect b) {
            return new Rect(Mth.lerp(t, a.x, b.x), Mth.lerp(t, a.y, b.y), Mth.lerp(t, a.w, b.w), Mth.lerp(t, a.h, b.h));
        }
    }

    /** 방금 고른(아직 확정 전인) 직업. null 이면 직업은 이미 정해져 있고 반지만 고른다. */
    @Nullable
    private final ClassDefinition picked;
    private boolean confirmOpen;  // 직업 + 반지 확인 창
    private long confirmAt;

    private final List<RingOption> options = RingOption.choices();
    private final List<ItemStack> icons = options.stream().map(RingOption::icon).toList();
    private final float[] hover = new float[options.size()];

    private int focus = -1;       // 커진 카드
    private boolean opening;      // true: 커지는 중/커짐, false: 작아지는 중
    private float progress;       // 0 카드, 1 설명 창
    private List<FormattedCharSequence> description = List.of();
    private double scroll;

    private boolean waiting;      // 서버 응답을 기다리는 중
    private long confirmedAt = -1;
    private long lastFrame = Util.getMillis();

    private int ts;
    private int cardW;
    private int cardH;
    private int cardY;

    public RingSelectScreen() {
        this(null);
    }

    public RingSelectScreen(@Nullable ClassDefinition picked) {
        super(Component.translatable("eomcraft_class.ring.title"));
        this.picked = picked;
    }

    // ------------------------------------------------------------------ 수명

    @Override
    protected void init() {
        ts = (width >= 520 && height >= 330) ? 2 : 1;
        int n = options.size();
        cardW = Mth.clamp((width - 32 - (n - 1) * gap()) / n, 56, 96);
        cardH = Mth.clamp((int) (height * 0.4), 80, 118);
        cardY = Math.max(16 + 9 * ts + 8, (height - cardH) / 2);
        if (focus >= 0) {
            buildDescription();
        }
    }

    public void onStateChanged() {
        boolean done = !ClientClassState.mustChooseRing()
                && (picked == null || picked.id.equals(ClientClassState.current()));
        if (waiting) {
            waiting = false;
            if (!done) {
                confirmOpen = false;
            } else {
                confirmedAt = Util.getMillis();
                play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.5f);
            }
        } else if (confirmedAt < 0 && (picked == null ? done : !ClientClassState.canChoose())) {
            onClose();
        }
    }

    @Override
    public void tick() {
        if (confirmedAt >= 0 && Util.getMillis() - confirmedAt > 500) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    // ------------------------------------------------------------------ 배치

    private int gap() {
        return width >= 400 ? 18 : 8;
    }

    private Rect card(int i) {
        int n = options.size();
        int total = n * cardW + (n - 1) * gap();
        return new Rect((width - total) / 2 + i * (cardW + gap()), cardY, cardW, cardH);
    }

    private int detailW() {
        return Math.min(270, width - 24);
    }

    private Rect detail() {
        int w = detailW();
        int want = HEADER_H + FOOTER_H + 12 + Math.max(3, description.size()) * LINE_H;
        int h = Math.min(want, Math.max(150, (int) (height * 0.72)));
        return new Rect((width - w) / 2, (height - h) / 2, w, h);
    }

    private int descViewH() {
        return (int) detail().h - HEADER_H - FOOTER_H - 8;
    }

    private double maxScroll() {
        return Math.max(0, description.size() * LINE_H - descViewH());
    }

    private Rect pickButton() {
        Rect d = detail();
        return new Rect(width / 2 - BUTTON_W - 5, d.y + d.h - 26, BUTTON_W, 20);
    }

    private Rect backButton() {
        Rect d = detail();
        return new Rect(width / 2 + 5, d.y + d.h - 26, BUTTON_W, 20);
    }

    private Component backLabel() {
        return Component.translatable("eomcraft_class.ring.to_class");
    }

    /** 왼쪽 위: 직업 선택으로 돌아가기. 직업이 이미 확정된 경우에는 없다. */
    private Rect toClassButton() {
        return new Rect(8, 8, font.width(backLabel()) + 16, 20);
    }

    private Rect dialog() {
        int w = Math.min(230, width - 20);
        int h = 12 + LINE_H + 8 + 24 + 4 + 24 + 12 + 20 + 10;
        return new Rect((width - w) / 2, (height - h) / 2, w, h);
    }

    private Rect yesButton() {
        Rect d = dialog();
        return new Rect(width / 2 - BUTTON_W - 5, d.y + d.h - 30, BUTTON_W, 20);
    }

    private Rect noButton() {
        Rect d = dialog();
        return new Rect(width / 2 + 5, d.y + d.h - 30, BUTTON_W, 20);
    }

    private Component name(int i) {
        return switch (options.get(i)) {
            case NONE -> Component.translatable("eomcraft_class.ring.none");
            case CURSED -> icons.get(i).getHoverName().copy().withStyle(ChatFormatting.RED);
            default -> icons.get(i).getHoverName();
        };
    }

    private void buildDescription() {
        List<Component> lines = options.get(focus) == RingOption.NONE
                ? List.of(Component.translatable("eomcraft_class.ring.none.desc"))
                : ShiftTooltip.lines(icons.get(focus));
        List<FormattedCharSequence> out = new ArrayList<>();
        for (Component line : lines) {
            if (line.getString().isBlank()) {
                out.add(FormattedCharSequence.EMPTY);
            } else {
                out.addAll(font.split(line, detailW() - 30));
            }
        }
        description = out;
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    // ------------------------------------------------------------------ 동작

    private void expand(int i) {
        focus = i;
        opening = true;
        progress = 0;
        scroll = 0;
        buildDescription();
        play(SoundEvents.UI_BUTTON_CLICK.value(), 1.2f, 0.6f);
    }

    private void collapse() {
        if (waiting || confirmedAt >= 0) {
            return;
        }
        opening = false;
        play(SoundEvents.UI_BUTTON_CLICK.value(), 0.8f, 0.5f);
    }

    private void openConfirm() {
        if (waiting || confirmedAt >= 0) {
            return;
        }
        confirmOpen = true;
        confirmAt = Util.getMillis();
        play(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.6f);
    }

    private void closeConfirm() {
        if (waiting || confirmedAt >= 0) {
            return;
        }
        confirmOpen = false;
        play(SoundEvents.UI_BUTTON_CLICK.value(), 0.8f, 0.5f);
    }

    private void accept() {
        if (waiting || confirmedAt >= 0) {
            return;
        }
        waiting = true;
        play(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.6f);
        String ring = options.get(focus).id;
        Network.toServer(picked == null ? new Network.ChooseRing(ring) : new Network.Choose(picked.id, ring));
    }

    private void backToClass() {
        play(SoundEvents.UI_BUTTON_CLICK.value(), 0.8f, 0.5f);
        Minecraft.getInstance().setScreen(new ClassSelectScreen(picked.id));
    }

    private void play(SoundEvent sound, float pitch, float volume) {
        float v = (float) (volume * ClassConfig.SOUND_VOLUME.get());
        if (v > 0.001f) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, v));
        }
    }

    // ------------------------------------------------------------------ 그리기

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        advance(dt);

        g.fillGradient(0, 0, width, height, BG_TOP, BG_BOTTOM);
        g.pose().pushPose();
        g.pose().translate(width / 2f, 16, 0);
        g.pose().scale(ts, ts, 1);
        centered(g, font, title, 0, 0, TITLE, true);
        g.pose().popPose();

        if (picked != null) {
            Rect b = toClassButton();
            button(g, font, (int) b.x, (int) b.y, (int) b.w, (int) b.h, backLabel(), ButtonStyle.NORMAL,
                    focus < 0 && b.has(mouseX, mouseY));
        }

        for (int i = 0; i < options.size(); i++) {
            boolean hov = focus < 0 && card(i).has(mouseX, mouseY);
            hover[i] = ClassConfig.REDUCE_MOTION.get() ? 0 : Mth.clamp(hover[i] + (hov ? dt : -dt) * 10f, 0, 1);
            if (i != focus) {
                renderCard(g, i, hov);
            }
        }
        if (focus < 0) {
            centered(g, font, Component.translatable("eomcraft_class.ring.hint"), width / 2, cardY + cardH + 12, MUTED, true);
        } else {
            renderDetail(g, confirmOpen ? -1000 : mouseX, confirmOpen ? -1000 : mouseY);
            if (confirmOpen) {
                renderConfirm(g, mouseX, mouseY, now);
            }
        }
    }

    private void advance(float dt) {
        if (focus < 0) {
            return;
        }
        if (ClassConfig.REDUCE_MOTION.get()) {
            progress = opening ? 1 : 0;
        } else {
            progress = Mth.clamp(progress + (opening ? dt / OPEN_SECONDS : -dt / CLOSE_SECONDS), 0, 1);
        }
        if (!opening && progress <= 0) {
            focus = -1;
        }
    }

    /** 커질 때는 살짝 넘쳤다가 돌아오고, 작아질 때는 부드럽게. */
    private float eased() {
        float p = progress;
        if (!opening) {
            return p * p * (3 - 2 * p);
        }
        float q = p - 1;
        return 1 + 2.2f * q * q * q + 1.2f * q * q;
    }

    private void renderCard(GuiGraphics g, int i, boolean hovered) {
        Rect c = card(i);
        float s = 1 + 0.05f * hover[i];
        g.pose().pushPose();
        g.pose().translate(c.x + c.w / 2, c.y + c.h / 2, 0);
        g.pose().scale(s, s, 1);
        g.pose().translate(-c.w / 2, -c.h / 2, 0);
        panel(g, 0, 0, cardW, cardH, hovered ? CARAMEL_LIGHT : RIM, PANEL);

        List<FormattedCharSequence> nameLines = font.split(name(i), cardW - 10);
        int nameH = nameLines.size() * LINE_H;
        int boxS = Math.min(cardW - 20, cardH - nameH - 26);
        int boxX = (cardW - boxS) / 2;
        int boxY = (cardH - boxS - 8 - nameH) / 2;
        slot(g, boxX, boxY, boxS, boxS);
        item(g, i, boxX + boxS / 2f, boxY + boxS / 2f, (boxS - 12) / 16f);
        int y = boxY + boxS + 8;
        for (FormattedCharSequence line : nameLines) {
            centered(g, font, line, cardW / 2, y, TITLE, true);
            y += LINE_H;
        }
        g.pose().popPose();
    }

    private void item(GuiGraphics g, int i, float cx, float cy, float scale) {
        g.pose().pushPose();
        g.pose().translate(cx - 8 * scale, cy - 8 * scale, 0);
        g.pose().scale(scale, scale, 1);
        g.renderItem(icons.get(i), 0, 0);
        g.pose().popPose();
    }

    /** 카드 자리에서 화면 가운데의 설명 창까지 커지는 판. 내용도 같은 비율로 커진다. */
    private void renderDetail(GuiGraphics g, int mx, int my) {
        Rect full = detail();
        Rect r = Rect.lerp(eased(), card(focus), full);
        float s = r.w / full.w;
        int w = (int) full.w;
        int h = (int) full.h;

        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(0, 0, width, height, withAlpha(0xFF080503, 0.62f * progress));
        int rx = Math.round(r.x);
        int ry = Math.round(r.y);
        panel(g, rx, ry, Math.round(r.w), Math.round(r.h), CARAMEL, PANEL);

        g.enableScissor(rx + 2, ry + 2, Math.round(r.x + r.w) - 2, Math.round(r.y + r.h) - 2);
        g.pose().pushPose();
        g.pose().translate(r.x, r.y, 0);
        g.pose().scale(s, s, 1);

        slot(g, 7, 6, 24, 24);
        item(g, focus, 19, 18, 1.25f);
        g.drawString(font, name(focus), 38, 14, TITLE, true);

        int viewH = descViewH();
        int top = HEADER_H + 4;
        g.fill(6, HEADER_H, w - 6, h - FOOTER_H, OUTLINE);
        g.fill(7, HEADER_H + 1, w - 7, h - FOOTER_H - 1, DESC_BG);
        g.enableScissor(rx, Math.round(r.y + top * s), Math.round(r.x + r.w), Math.round(r.y + (top + viewH) * s));
        int y = top - (int) scroll;
        for (FormattedCharSequence line : description) {
            g.drawString(font, line, 13, y, TEXT, true);
            y += LINE_H;
        }
        g.disableScissor();
        scrollbar(g, w - 11, top, viewH, description.size() * LINE_H, scroll);

        // 버튼 (판 안쪽 좌표로 그린다)
        boolean ready = opening && progress >= 1;
        Rect pick = pickButton();
        Rect back = backButton();
        button(g, font, (int) (pick.x - full.x), (int) (pick.y - full.y), BUTTON_W, 20,
                Component.translatable("eomcraft_class.screen.pick"), ButtonStyle.PRIMARY, ready && pick.has(mx, my));
        button(g, font, (int) (back.x - full.x), (int) (back.y - full.y), BUTTON_W, 20,
                Component.translatable("eomcraft_class.ring.back"), ButtonStyle.NORMAL, ready && back.has(mx, my));
        g.pose().popPose();
        g.disableScissor();
        g.pose().popPose();
    }

    /** 고른 직업과 반지를 함께 보여 주고 마지막으로 묻는 창. */
    private void renderConfirm(GuiGraphics g, int mx, int my, long now) {
        float p = ClassConfig.REDUCE_MOTION.get() ? 1f : Math.min(1f, (now - confirmAt) / 180f);
        Rect d = dialog();
        int x = (int) d.x;
        int w = (int) d.w;
        g.pose().pushPose();
        g.pose().translate(0, 0, 800);
        g.fill(0, 0, width, height, withAlpha(0xFF080503, 0.62f * p));
        float s = Mth.lerp(1f - (1f - p) * (1f - p), 0.85f, 1f);
        g.pose().translate(width / 2f, height / 2f, 0);
        g.pose().scale(s, s, 1);
        g.pose().translate(-width / 2f, -height / 2f, 0);

        panel(g, x, (int) d.y, w, (int) d.h, CARAMEL, PANEL);
        int y = (int) d.y + 12;
        centered(g, font, Component.translatable("eomcraft_class.ring.confirm"), width / 2, y, TITLE, true);
        y += LINE_H + 8;
        ClassDefinition def = picked != null ? picked : ClientClassState.currentClass();
        if (def != null) {
            confirmRow(g, x + 12, y, w - 24, def.iconStack(), "eomcraft_class.ring.confirm.class", def.name);
        }
        y += 28;
        confirmRow(g, x + 12, y, w - 24, icons.get(focus), "eomcraft_class.ring.confirm.ring", name(focus));

        boolean busy = waiting || confirmedAt >= 0;
        Component yes = confirmedAt >= 0 ? Component.translatable("eomcraft_class.ring.picked")
                : waiting ? Component.literal("...") : Component.translatable("eomcraft_class.dialog.yes");
        Rect yb = yesButton();
        Rect nb = noButton();
        button(g, font, (int) yb.x, (int) yb.y, BUTTON_W, 20, yes,
                busy ? ButtonStyle.DISABLED : ButtonStyle.PRIMARY, yb.has(mx, my));
        button(g, font, (int) nb.x, (int) nb.y, BUTTON_W, 20, Component.translatable("eomcraft_class.dialog.no"),
                busy ? ButtonStyle.DISABLED : ButtonStyle.NORMAL, nb.has(mx, my));
        g.pose().popPose();
    }

    private void confirmRow(GuiGraphics g, int x, int y, int w, ItemStack icon, String labelKey, Component value) {
        g.fill(x, y, x + w, y + 24, PANEL_DARK);
        slot(g, x + 3, y + 3, 18, 18);
        g.renderItem(icon, x + 4, y + 4);
        Component label = Component.translatable(labelKey);
        g.drawString(font, label, x + 27, y + 8, MUTED, false);
        g.drawString(font, value, x + w - 7 - font.width(value), y + 8, GOLD, true);
    }

    // ------------------------------------------------------------------ 입력

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) {
            return true;
        }
        if (confirmOpen) {
            // 창이 뜨는 동안의 더블 클릭은 무시한다.
            if (Util.getMillis() - confirmAt >= 180) {
                if (yesButton().has(mx, my)) {
                    accept();
                } else if (noButton().has(mx, my)) {
                    closeConfirm();
                }
            }
            return true;
        }
        if (focus < 0) {
            if (picked != null && toClassButton().has(mx, my)) {
                backToClass();
                return true;
            }
            for (int i = 0; i < options.size(); i++) {
                if (card(i).has(mx, my)) {
                    expand(i);
                    break;
                }
            }
            return true;
        }
        // 커지는 동안의 클릭(더블 클릭)으로 바로 선택되지 않게 한다.
        if (opening && progress >= 1) {
            if (pickButton().has(mx, my)) {
                openConfirm();
            } else if (backButton().has(mx, my) || !detail().has(mx, my)) {
                collapse();
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (focus >= 0 && !confirmOpen) {
            scroll = Mth.clamp(scroll - delta * LINE_H * 2, 0, maxScroll());
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == InputConstants.KEY_ESCAPE) {
            if (confirmOpen) {
                closeConfirm();
            } else if (focus >= 0) {
                collapse();
            } else if (picked != null) {
                backToClass();
            } else if (confirmedAt < 0) {
                // 반지를 고르기 전에는 닫을 수 없다. 게임 메뉴를 닫으면 다시 이 화면이 열린다.
                Minecraft.getInstance().setScreen(new PauseScreen(true));
            }
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
