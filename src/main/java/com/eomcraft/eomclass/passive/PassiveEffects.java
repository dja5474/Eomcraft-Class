package com.eomcraft.eomclass.passive;

import com.eomcraft.eomclass.EomClass;
import java.util.List;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 적에게 거는 상태와, 플레이어에게 패시브 상태를 아이콘으로 보여 주는 효과. */
public final class PassiveEffects {
    private PassiveEffects() {
    }

    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, EomClass.MOD_ID);

    /** CRACKED 한 단계가 깎는 방어력 비율. */
    public static final double CRACK_STEP = 0.05;

    /** 움직임과 AI 를 멈춘다 (LivingEntityMixin). */
    public static final RegistryObject<MobEffect> STUN = EFFECTS.register("stun", () -> new Harmful(0xF2D64B)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, "0f0f3c0e-6d0b-4d0a-9a55-1d2f2a0c1b01", -1, Operation.MULTIPLY_TOTAL));
    public static final RegistryObject<MobEffect> ROOT = EFFECTS.register("root", () -> new Root()
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, "0f0f3c0e-6d0b-4d0a-9a55-1d2f2a0c1b02", -1, Operation.MULTIPLY_TOTAL)
            .addAttributeModifier(Attributes.FLYING_SPEED, "0f0f3c0e-6d0b-4d0a-9a55-1d2f2a0c1b03", -1, Operation.MULTIPLY_TOTAL));
    public static final RegistryObject<MobEffect> CRACKED = EFFECTS.register("cracked", () -> new Harmful(0x9A8A78)
            .addAttributeModifier(Attributes.ARMOR, "0f0f3c0e-6d0b-4d0a-9a55-1d2f2a0c1b04", -CRACK_STEP, Operation.MULTIPLY_TOTAL));

    // 아래는 표시용. 걸려 있는지 여부가 곧 패시브의 상태다.
    public static final RegistryObject<MobEffect> SOULS = indicator("souls", 0x6FD6C8);
    public static final RegistryObject<MobEffect> SPELL_SWORD = indicator("spell_sword", 0x9B6BFF);
    public static final RegistryObject<MobEffect> ONE_STRIKE = indicator("one_strike", 0xE8E8F0);
    public static final RegistryObject<MobEffect> ENTRENCHED = indicator("entrenched", 0xB08A4E);
    public static final RegistryObject<MobEffect> STONE_SHELL = indicator("stone_shell", 0x9C8B73);
    public static final RegistryObject<MobEffect> STATIC_CHARGE = indicator("static_charge", 0x7FE3FF);
    public static final RegistryObject<MobEffect> SPACE_ECHO = indicator("space_echo", 0xC85CFF);
    public static final RegistryObject<MobEffect> SPELL_BREAK = indicator("spell_break", 0xFFE79A);

    public static final List<RegistryObject<MobEffect>> INDICATORS =
            List.of(SOULS, SPELL_SWORD, ONE_STRIKE, ENTRENCHED, STONE_SHELL, STATIC_CHARGE, SPACE_ECHO, SPELL_BREAK);

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
    }

    private static RegistryObject<MobEffect> indicator(String id, int color) {
        return EFFECTS.register(id, () -> new Indicator(color));
    }

    private static class Harmful extends MobEffect {
        Harmful(int color) {
            super(MobEffectCategory.HARMFUL, color);
        }
    }

    private static final class Root extends Harmful {
        Root() {
            super(0x8FD8FF);
        }

        @Override
        public boolean isDurationEffectTick(int duration, int amplifier) {
            return true;
        }

        /** 뛰거나 밀려서 빠져나가지 못하게 한다. */
        @Override
        public void applyEffectTick(LivingEntity entity, int amplifier) {
            Vec3 v = entity.getDeltaMovement();
            entity.setDeltaMovement(0, Math.min(v.y, 0), 0);
        }
    }

    /** 우유로 지워지지 않는다. */
    private static final class Indicator extends MobEffect {
        Indicator(int color) {
            super(MobEffectCategory.BENEFICIAL, color);
        }

        @Override
        public List<ItemStack> getCurativeItems() {
            return new java.util.ArrayList<>();
        }
    }
}
