package com.eomcraft.eomclass.passive;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/** 접속해 있는 동안만 유지되는 패시브 상태. 시각은 모두 서버 틱. */
final class PassiveState {
    /** 이 상태가 어느 직업의 것인지. 직업이 바뀌면 새로 만든다. */
    final String classId;

    long lastAttack;
    long critTick = -1;

    boolean stealthUsed;
    long stealthTick = -1;
    long stealthReadyAt;
    long oathReadyAt;

    /** 대상별 타격 횟수 (균열, 동상). */
    final Map<UUID, Hits> hits = new HashMap<>();
    /** 사냥감 표식이 끝나는 틱. */
    final Map<UUID, Long> marks = new HashMap<>();

    @Nullable
    Vec3 lastPos;
    int stillTicks;
    int sprintTicks;

    @Nullable
    String lastSpell;
    long lastSpellTick = -1000;
    /** 주문 검: 시전할 때의 주문력 배수. */
    double swordPower = 1;

    long teleportTick = -1;
    /** 순간이동한 순간에 이미 잔향이 있었는지 (그 순간이동 자신이 '다음 주문'이 된다). */
    boolean echoBeforeTeleport;

    PassiveState(String classId, long now) {
        this.classId = classId;
        this.lastAttack = now;
    }

    static final class Hits {
        int count;
        long last;
    }

    /** 때린 횟수를 올리고, need 번째면 0 으로 되돌리며 true. */
    boolean countHit(UUID target, int need, long now, int window) {
        Hits h = hits.computeIfAbsent(target, k -> new Hits());
        if (now - h.last > window) {
            h.count = 0;
        }
        h.last = now;
        if (++h.count < need) {
            return false;
        }
        h.count = 0;
        return true;
    }

    void prune(long now) {
        hits.values().removeIf(h -> now - h.last > 1200);
        marks.values().removeIf(until -> until < now);
    }
}
