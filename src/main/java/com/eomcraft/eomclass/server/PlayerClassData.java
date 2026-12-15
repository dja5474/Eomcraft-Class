package com.eomcraft.eomclass.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/**
 * 플레이어 직업 저장. Forge 의 PERSISTED_NBT_TAG 아래에 두어 죽어도 유지된다.
 */
public final class PlayerClassData {
    private PlayerClassData() {
    }

    private static final String ROOT = "eomcraft_class";
    private static final String CLASS = "class";
    private static final String KIT_GIVEN = "kitGiven";
    private static final String RING = "ring";
    private static final String REMOVED = "removed";
    private static final String RING_PENDING = "ringPending";

    private static CompoundTag tag(Player player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!player.getPersistentData().contains(Player.PERSISTED_NBT_TAG)) {
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        }
        CompoundTag root = persisted.getCompound(ROOT);
        if (!persisted.contains(ROOT)) {
            persisted.put(ROOT, root);
        }
        return root;
    }

    /** 직업이 없으면 빈 문자열. */
    public static String getClassId(Player player) {
        return tag(player).getString(CLASS);
    }

    public static boolean hasClass(Player player) {
        return !getClassId(player).isEmpty();
    }

    public static void setClassId(Player player, String id) {
        if (id == null || id.isEmpty()) {
            tag(player).remove(CLASS);
        } else {
            tag(player).putString(CLASS, id);
        }
    }

    public static boolean kitGiven(Player player) {
        return tag(player).getBoolean(KIT_GIVEN);
    }

    public static void setKitGiven(Player player, boolean given) {
        tag(player).putBoolean(KIT_GIVEN, given);
    }

    /** 마지막으로 고른 반지 (RingOption 의 id). 고른 적이 없으면 빈 문자열. */
    public static String getRing(Player player) {
        return tag(player).getString(RING);
    }

    public static void setRing(Player player, String id) {
        tag(player).putString(RING, id);
    }

    /** 반지 선택 화면을 띄워야 하는지. */
    public static boolean ringPending(Player player) {
        return tag(player).getBoolean(RING_PENDING);
    }

    public static void setRingPending(Player player, boolean pending) {
        tag(player).putBoolean(RING_PENDING, pending);
    }

    /** /eomclass remove 로 직업을 지운 상태. 다시 고르라고 할 때까지 직업 없이 지낸다. */
    public static boolean removed(Player player) {
        return tag(player).getBoolean(REMOVED);
    }

    public static void setRemoved(Player player, boolean removed) {
        tag(player).putBoolean(REMOVED, removed);
    }

    /** 패시브 쿨타임처럼 재접속해도 남아야 하는 시각 (게임 시간). */
    public static long getTime(Player player, String key) {
        return tag(player).getLong(key);
    }

    public static void setTime(Player player, String key, long gameTime) {
        tag(player).putLong(key, gameTime);
    }
}
