package com.eomcraft.eomclass.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * eomcraft_class-common.toml / eomcraft_class-client.toml.
 * 직업 자체(목록, 아이콘, 능력치, 시작 장비, 스킬)는 config/eomcraft_class/classes/*.json 에서 설정한다.
 */
public final class ClassConfig {
    private ClassConfig() {
    }

    // ---------------------------------------------------------------- common
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec.BooleanValue ALLOW_RESELECTION;
    public static final ForgeConfigSpec.BooleanValue KIT_ON_CHANGE;
    public static final ForgeConfigSpec.BooleanValue ANNOUNCE_SELECTIONS;
    public static final ForgeConfigSpec.IntValue OPEN_DELAY_TICKS;
    public static final ForgeConfigSpec.BooleanValue PROTECTION_ENABLED;
    public static final ForgeConfigSpec.BooleanValue PROTECTION_BLOCK_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue PROTECTION_CLEAR_FIRE;
    public static final ForgeConfigSpec.BooleanValue PROTECTION_RESET_FALL;
    public static final ForgeConfigSpec.BooleanValue PROTECTION_KEEP_AIR;
    public static final ForgeConfigSpec.BooleanValue PROTECTION_KEEP_FOOD;
    public static final ForgeConfigSpec.BooleanValue PROTECTION_KEEP_HEALTH;

    // ---------------------------------------------------------------- client
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final ForgeConfigSpec.BooleanValue REDUCE_MOTION;
    public static final ForgeConfigSpec.DoubleValue SOUND_VOLUME;
    public static final ForgeConfigSpec.BooleanValue PLAYER_PREVIEW;
    public static final ForgeConfigSpec.BooleanValue SKILL_HUD_ENABLED;
    public static final ForgeConfigSpec.BooleanValue SKILL_HUD_ALWAYS_VISIBLE;
    public static final ForgeConfigSpec.IntValue SKILL_HUD_X;
    public static final ForgeConfigSpec.IntValue SKILL_HUD_Y;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Classes are defined as JSON files in config/eomcraft_class/classes/.",
                        "See config/eomcraft_class/classes/README.md. Run /reload or /eomclass reload after editing.")
                .push("classes");
        ALLOW_RESELECTION = b.comment("Let players change their class with /eomclass or the class menu key. Operators can always change it.")
                .define("allowReselection", false);
        KIT_ON_CHANGE = b.comment("Give the starting kit again when a player changes class. When false only the first class a player picks hands out its kit.")
                .define("kitOnChange", false);
        ANNOUNCE_SELECTIONS = b.comment("Tell every player in chat when someone picks a class.")
                .define("announceSelections", false);
        b.pop();

        b.push("menu");
        OPEN_DELAY_TICKS = b.comment("Ticks to wait after joining before the class menu opens for players without a class.")
                .defineInRange("openDelayTicks", 40, 0, 400);
        b.pop();

        b.comment("Keeps players safe until they have picked both a class and a ring.").push("setup_protection");
        PROTECTION_ENABLED = b.define("enabled", true);
        PROTECTION_BLOCK_DAMAGE = b.define("blockDamage", true);
        PROTECTION_CLEAR_FIRE = b.define("clearFire", true);
        PROTECTION_RESET_FALL = b.define("resetFallDistance", true);
        PROTECTION_KEEP_AIR = b.define("keepAirFull", true);
        PROTECTION_KEEP_FOOD = b.define("keepFoodFull", true);
        PROTECTION_KEEP_HEALTH = b.define("keepHealthFull", true);
        b.pop();

        COMMON_SPEC = b.build();

        ForgeConfigSpec.Builder c = new ForgeConfigSpec.Builder();
        c.push("screen");
        REDUCE_MOTION = c.comment("Disables carousel slides, pops and the idle bob in the class menu.")
                .define("reduceMotion", false);
        SOUND_VOLUME = c.comment("Volume of the class menu sounds.")
                .defineInRange("soundVolume", 1.0, 0.0, 2.0);
        PLAYER_PREVIEW = c.comment("Show your character wearing the class's starting gear in the class menu.")
                .define("playerPreview", true);
        c.pop();

        c.comment("The skill slots on the left side of the screen. Skills themselves are not implemented yet; this only draws them.")
                .push("skill_hud");
        SKILL_HUD_ENABLED = c.define("enabled", true);
        SKILL_HUD_ALWAYS_VISIBLE = c.comment("Keep the slots visible outside of combat. When false they show for 10 seconds after you hit or get hit.")
                .define("alwaysVisible", true);
        SKILL_HUD_X = c.comment("Distance from the left edge of the screen.")
                .defineInRange("x", 8, 0, 4000);
        SKILL_HUD_Y = c.comment("Offset from the vertical centre of the screen.")
                .defineInRange("y", 40, -2000, 2000);
        c.pop();

        CLIENT_SPEC = c.build();
    }
}
