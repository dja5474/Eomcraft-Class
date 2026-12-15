package com.eomcraft.eomclass.data;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * 모드 코드로 작동하는 패시브. 직업 파일의 passive 칸에 id 를 적으면 켜지고,
 * "values" 로 아래 기본 수치를 바꿀 수 있다.
 */
public enum Passive {
    // 근접
    BACKSTAB("backstab", "damage", 0.5, "invisible_seconds", 2, "cooldown", 15),
    OATH_OF_LIGHT("oath_of_light", "range", 6, "absorption", 4, "seconds", 10, "cooldown", 8),
    BLOOD_FRENZY("blood_frenzy", "attack_speed_per_10", 0.03),
    SPELL_SWORD("spell_sword", "seconds", 5, "damage", 0.3),
    KEEP_DISTANCE("keep_distance", "distance", 3, "damage", 0.2),
    FRACTURE("fracture", "hits", 4, "stun_seconds", 1, "boss_armor_reduction", 0.2, "boss_seconds", 5),
    SOUL_HARVEST("soul_harvest", "max_souls", 10, "damage_per_soul", 0.02, "revive_health", 0.3, "cooldown", 300),
    ONE_STRIKE("one_strike", "seconds", 3),
    // 원거리
    PREY_MARK("prey_mark", "seconds", 5, "damage", 0.15),
    ENTRENCHED("entrenched", "seconds", 1.5, "pierce", 1),
    // 술사
    EMBERS("embers", "range", 3, "fire_seconds", 5),
    STONE_SHELL("stone_shell", "armor", 1, "seconds", 6, "max_stacks", 5),
    FROSTBITE("frostbite", "hits", 3, "window_seconds", 10, "root_seconds", 1.5, "boss_slow_seconds", 3),
    BLOOD_PACT("blood_pact", "mana_per_health", 20),
    TAILWIND("tailwind", "damage", 0.15),
    STATIC_CHARGE("static_charge", "sprint_seconds", 5, "targets", 2, "range", 6, "damage", 0.5),
    SPACE_ECHO("space_echo", "seconds", 3, "cooldown_reduction", 0.3),
    ABYSSAL_GAZE("abyssal_gaze", "max_power", 0.25),
    SOAKED("soaked", "mana_regen", 0.5, "slow_seconds", 3),
    SOUL_TETHER("soul_tether", "share", 0.15, "range", 32),
    // 신성·지원
    UNDYING_LANTERN("undying_lantern", "range", 8, "shadow_reduction", 0.1),
    OVERFLOWING_GRACE("overflowing_grace", "ratio", 0.5, "max_absorption", 0.5),
    SPELL_BREAK("spell_break", "seconds", 10, "damage", 0.5),
    ELIXIR_MASTERY("elixir_mastery", "duration", 0.3, "splash_range", 0.5),
    // 생활
    DANGER_SENSE("danger_sense", "range", 24, "health", 0.3, "speed", 0.2),
    VEIN_SENSE("vein_sense", "y", 0, "chance", 0.1),
    FIELD_REPAIR("field_repair", "range", 4, "durability_per_second", 2),
    HEARTY_MEAL("hearty_meal", "range", 8, "share", 0.5),
    WATER_LIFE("water_life", "damage", 0.15),
    BOUNTIFUL_HARVEST("bountiful_harvest", "chance", 0.3, "range", 5, "growth_per_second", 5);

    public final String id;
    public final Map<String, Double> defaults;

    Passive(String id, Object... defaults) {
        this.id = id;
        Map<String, Double> map = new LinkedHashMap<>();
        for (int i = 0; i < defaults.length; i += 2) {
            map.put((String) defaults[i], ((Number) defaults[i + 1]).doubleValue());
        }
        this.defaults = map;
    }

    @Nullable
    public static Passive byId(String id) {
        for (Passive p : values()) {
            if (p.id.equals(id)) {
                return p;
            }
        }
        return null;
    }
}
