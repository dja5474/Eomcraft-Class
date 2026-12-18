package com.eomcraft.eomclass.client;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.client.screen.ClassSelectScreen;
import com.eomcraft.eomclass.client.screen.RingSelectScreen;
import com.eomcraft.eomclass.data.ClassDefinition;
import com.eomcraft.eomclass.data.ClassRegistry;
import com.eomcraft.eomclass.network.Network;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;

/** 클라이언트가 알고 있는 직업 목록과 내 직업 상태. */
public final class ClientClassState {
    private ClientClassState() {
    }

    private static List<ClassDefinition> classes = List.of();
    private static String current = "";
    private static boolean mustChoose;
    private static boolean canChoose;
    private static boolean mustChooseRing;
    private static boolean ringNext;

    public static void onSyncClasses(Map<String, String> json) {
        List<ClassDefinition> list = new ArrayList<>();
        json.forEach((id, s) -> {
            try {
                list.add(ClassDefinition.parse(id, s));
            } catch (Exception e) {
                EomClass.LOGGER.warn("[eomcraft_class] Bad class '{}' from server: {}", id, e.getMessage());
            }
        });
        list.sort(ClassRegistry.ORDER);
        classes = List.copyOf(list);
        if (Minecraft.getInstance().screen instanceof ClassSelectScreen s) {
            s.onClassesChanged();
        }
    }

    public static void onState(Network.State p) {
        current = p.current();
        mustChoose = p.mustChoose();
        canChoose = p.canChoose();
        mustChooseRing = p.mustChooseRing();
        ringNext = p.ringNext();
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ClassSelectScreen s) {
            s.onStateChanged();
        } else if (mc.screen instanceof RingSelectScreen s) {
            s.onStateChanged();
        } else if (p.open() && mc.player != null) {
            mc.setScreen(mustChooseRing ? new RingSelectScreen() : new ClassSelectScreen(null, p.browse()));
        }
    }

    public static void reset() {
        classes = List.of();
        current = "";
        mustChoose = false;
        canChoose = false;
        mustChooseRing = false;
        ringNext = false;
    }

    public static List<ClassDefinition> selectable() {
        return classes.stream().filter(d -> !d.hidden).toList();
    }

    @Nullable
    public static ClassDefinition currentClass() {
        for (ClassDefinition d : classes) {
            if (d.id.equals(current)) {
                return d;
            }
        }
        return null;
    }

    public static String current() {
        return current;
    }

    public static boolean mustChoose() {
        return mustChoose;
    }

    /** 직업을 고르면 반지 선택으로 넘어가야 한다. */
    public static boolean ringNext() {
        return ringNext;
    }

    /** 직업은 골랐고 반지를 아직 안 골랐다. */
    public static boolean mustChooseRing() {
        return mustChooseRing;
    }

    public static boolean canChoose() {
        return canChoose;
    }
}
