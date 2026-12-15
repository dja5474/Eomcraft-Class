package com.eomcraft.eomclass.passive;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.data.ActivePassive;
import com.eomcraft.eomclass.data.Passive;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 상태를 계속 지켜봐야 하는 패시브. */
@Mod.EventBusSubscriber(modid = EomClass.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TickPassives {
    private TickPassives() {
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Passives.forget(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        Passives.forgetAll();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        PassiveState state = Passives.state(player);
        long now = Passives.now(player);
        everyTick(player, state, now);
        // 접속자마다 다른 틱에 처리한다.
        long slot = now + player.getId();
        if (slot % 5 == 0) {
            attributes(player);
        }
        if (slot % 10 == 0) {
            lantern(player);
        }
        if (slot % 20 == 0) {
            everySecond(player);
        }
        if (slot % 200 == 0) {
            state.prune(now);
        }
    }

    private static void everyTick(ServerPlayer player, PassiveState state, long now) {
        if (!player.hasEffect(MobEffects.INVISIBILITY)) {
            state.stealthUsed = false;
        }
        ActivePassive p = Passives.find(player, Passive.ONE_STRIKE);
        Passives.toggle(player, PassiveEffects.ONE_STRIKE, p != null && CombatPassives.strikeReady(player, p, state, now));

        p = Passives.find(player, Passive.ENTRENCHED);
        if (p != null) {
            Vec3 pos = player.position();
            state.stillTicks = state.lastPos != null && state.lastPos.distanceToSqr(pos) < 1e-4 ? state.stillTicks + 1 : 0;
            state.lastPos = pos;
            boolean planted = state.stillTicks >= p.ticks("seconds");
            Passives.toggle(player, PassiveEffects.ENTRENCHED, planted);
            Passives.modifier(player, Attributes.KNOCKBACK_RESISTANCE, Passive.ENTRENCHED, planted ? 1 : 0, Operation.ADDITION);
        }

        p = Passives.find(player, Passive.STATIC_CHARGE);
        if (p != null && player.isSprinting() && !player.hasEffect(PassiveEffects.STATIC_CHARGE.get()) && ++state.sprintTicks >= p.ticks("sprint_seconds")) {
            state.sprintTicks = 0;
            Passives.show(player, PassiveEffects.STATIC_CHARGE, -1, 0);
            player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(0.5), player.getZ(), 20, 0.4, 0.6, 0.4, 0.1);
        }
    }

    private static void attributes(ServerPlayer player) {
        ActivePassive p;
        if ((p = Passives.find(player, Passive.BLOOD_FRENZY)) != null) {
            int steps = (int) Math.floor(Passives.missingHealth(player) * 10 + 1e-4);
            Passives.modifier(player, Attributes.ATTACK_SPEED, Passive.BLOOD_FRENZY, steps * p.get("attack_speed_per_10"), Operation.MULTIPLY_BASE);
        }
        if ((p = Passives.find(player, Passive.STONE_SHELL)) != null) {
            Passives.modifier(player, Attributes.ARMOR, Passive.STONE_SHELL, Passives.stacks(player, PassiveEffects.STONE_SHELL) * p.get("armor"), Operation.ADDITION);
        }
        if ((p = Passives.find(player, Passive.ABYSSAL_GAZE)) != null) {
            // 1% 단위로만 바꿔 동기화를 줄인다.
            double missing = Math.round(Passives.missingHealth(player) * 100) / 100.0;
            Passives.modifier(player, Magic.attribute("eldritch_spell_power"), Passive.ABYSSAL_GAZE, missing * p.get("max_power"), Operation.MULTIPLY_BASE);
        }
        if ((p = Passives.find(player, Passive.SOAKED)) != null) {
            Passives.modifier(player, Magic.attribute("mana_regen"), Passive.SOAKED, player.isInWaterRainOrBubble() ? p.get("mana_regen") : 0, Operation.MULTIPLY_BASE);
        }
        if ((p = Passives.find(player, Passive.DANGER_SENSE)) != null) {
            boolean low = player.getHealth() <= player.getMaxHealth() * p.get("health");
            Passives.modifier(player, Attributes.MOVEMENT_SPEED, Passive.DANGER_SENSE, low ? p.get("speed") : 0, Operation.MULTIPLY_BASE);
        }
    }

    private static void lantern(ServerPlayer player) {
        ActivePassive p = Passives.find(player, Passive.UNDYING_LANTERN);
        if (p == null || !(player.getMainHandItem().is(Passives.HAND_LIGHTS) || player.getOffhandItem().is(Passives.HAND_LIGHTS))) {
            return;
        }
        for (ServerPlayer ally : Party.near(player, p.get("range"), true)) {
            ally.removeEffect(MobEffects.BLINDNESS);
            ally.removeEffect(MobEffects.DARKNESS);
        }
    }

    private static void everySecond(ServerPlayer player) {
        ActivePassive p;
        if ((p = Passives.find(player, Passive.VEIN_SENSE)) != null && player.getY() < p.get("y")) {
            MobEffectInstance e = player.getEffect(MobEffects.NIGHT_VISION);
            // 10초 밑으로 내려가면 화면이 깜빡이므로 그 전에 갱신한다.
            if (e == null || !e.isInfiniteDuration() && e.getDuration() < 240) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, true));
            }
        }
        if ((p = Passives.find(player, Passive.FIELD_REPAIR)) != null && player.isShiftKeyDown()) {
            repair(player, p);
        }
        if ((p = Passives.find(player, Passive.BOUNTIFUL_HARVEST)) != null) {
            grow(player, p);
        }
    }

    private static void repair(ServerPlayer player, ActivePassive p) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (!main.isDamaged() && !off.isDamaged()) {
            return;
        }
        int r = p.count("range");
        BlockPos center = player.blockPosition();
        boolean near = BlockPos.betweenClosedStream(center.offset(-r, -r, -r), center.offset(r, r, r))
                .anyMatch(pos -> player.level().isLoaded(pos) && player.level().getBlockState(pos).is(Passives.REPAIR_STATIONS));
        if (!near) {
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isDamaged()) {
                stack.setDamageValue(Math.max(0, stack.getDamageValue() - p.count("durability_per_second")));
            }
        }
        player.serverLevel().sendParticles(ParticleTypes.WAX_ON, player.getX(), player.getY(0.6), player.getZ(), 3, 0.3, 0.2, 0.3, 0.02);
    }

    /** 주변의 아무 칸이나 골라, 작물이면 한 번 더 자랄 기회를 준다. */
    private static void grow(ServerPlayer player, ActivePassive p) {
        ServerLevel level = player.serverLevel();
        RandomSource random = level.random;
        int r = p.count("range");
        for (int i = 0; i < p.count("growth_per_second"); i++) {
            BlockPos pos = player.blockPosition().offset(random.nextInt(2 * r + 1) - r, random.nextInt(3) - 1, random.nextInt(2 * r + 1) - r);
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.CROPS) && state.isRandomlyTicking()) {
                state.randomTick(level, pos, random);
                if (level.getBlockState(pos) != state) {
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0);
                }
            }
        }
    }
}
