package com.eomcraft.eomclass.passive;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.data.ActivePassive;
import com.eomcraft.eomclass.data.Passive;
import com.eomcraft.eomclass.server.PlayerClassData;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** 때리고, 맞고, 처치할 때 작동하는 패시브. */
@Mod.EventBusSubscriber(modid = EomClass.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CombatPassives {
    private CombatPassives() {
    }

    private static final ResourceKey<DamageType> HOLY = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation("irons_spellbooks", "holy_magic"));

    private record ExtraHit(LivingEntity target, ServerPlayer player, float amount) {
    }

    private static final List<ExtraHit> EXTRA_HITS = new ArrayList<>();

    /** 손에 든 무기로 직접 때린 피해 (투사체, 주문, 가시 제외). */
    private static boolean isMelee(DamageSource source, ServerPlayer player) {
        return source.getDirectEntity() == player && !Magic.isMagic(source) && !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_EXPLOSION);
    }

    // ------------------------------------------------------------------ 주는 피해

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDealDamage(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || target == player || event.getAmount() <= 0) {
            return;
        }
        PassiveState state = Passives.state(player);
        long now = Passives.now(player);
        DamageSource source = event.getSource();
        ActivePassive p;

        if (isMelee(source, player)) {
            onMelee(event, player, target, state, now);
        } else if (source.getDirectEntity() instanceof Projectile || source.is(DamageTypeTags.IS_PROJECTILE)) {
            if ((p = Passives.find(player, Passive.PREY_MARK)) != null) {
                // 표식이 새로 찍힌 이 한 발에는 추가 피해가 없다.
                boost(event, state.marks.getOrDefault(target.getUUID(), 0L) >= now ? p.get("damage") : 0);
                state.marks.put(target.getUUID(), now + p.ticks("seconds"));
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, p.ticks("seconds"), 0, false, false), player);
            }
        }
        // 투사체가 아닌 공격도 표식 대상이면 추가 피해.
        if (!(source.getDirectEntity() instanceof Projectile) && !source.is(DamageTypeTags.IS_PROJECTILE)
                && (p = Passives.find(player, Passive.PREY_MARK)) != null && state.marks.getOrDefault(target.getUUID(), 0L) >= now) {
            boost(event, p.get("damage"));
        }
        if ((p = Passives.find(player, Passive.WATER_LIFE)) != null && player.isInWaterRainOrBubble()) {
            boost(event, p.get("damage"));
        }

        ResourceLocation school = Magic.school(source);
        if (school != null) {
            onSpellHit(event, player, target, state, now, school);
        }
    }

    private static void boost(LivingHurtEvent event, double bonus) {
        event.setAmount((float) (event.getAmount() * (1 + bonus)));
    }

    private static void onMelee(LivingHurtEvent event, ServerPlayer player, LivingEntity target, PassiveState state, long now) {
        ItemStack weapon = player.getMainHandItem();
        ActivePassive p;
        if ((p = Passives.find(player, Passive.BACKSTAB)) != null) {
            boolean stealth = player.hasEffect(MobEffects.INVISIBILITY) && (!state.stealthUsed || state.stealthTick == now);
            if (stealth) {
                state.stealthUsed = true;
                state.stealthTick = now;
            }
            if (stealth || isBehind(player, target)) {
                boost(event, p.get("damage"));
                if (target.level() instanceof ServerLevel level) {
                    level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
                }
            }
        }
        if ((p = Passives.find(player, Passive.SPELL_SWORD)) != null && player.hasEffect(PassiveEffects.SPELL_SWORD.get())
                && (weapon.getItem() instanceof SwordItem || weapon.is(ItemTags.SWORDS))) {
            boost(event, p.get("damage") * state.swordPower);
            player.removeEffect(PassiveEffects.SPELL_SWORD.get());
        }
        if ((p = Passives.find(player, Passive.KEEP_DISTANCE)) != null && distance(player, target) >= p.get("distance")) {
            boost(event, p.get("damage"));
        }
        if ((p = Passives.find(player, Passive.SOUL_HARVEST)) != null && isScythe(weapon)) {
            boost(event, p.get("damage_per_soul") * Passives.stacks(player, PassiveEffects.SOULS));
        }
        if ((p = Passives.find(player, Passive.FRACTURE)) != null && state.countHit(target.getUUID(), p.count("hits"), now, 1200)) {
            if (Passives.isBoss(target)) {
                int level = Math.max(1, (int) Math.round(p.get("boss_armor_reduction") / PassiveEffects.CRACK_STEP));
                target.addEffect(new MobEffectInstance(PassiveEffects.CRACKED.get(), p.ticks("boss_seconds"), level - 1), player);
            } else {
                target.addEffect(new MobEffectInstance(PassiveEffects.STUN.get(), p.ticks("stun_seconds"), 0), player);
            }
            player.level().playSound(null, target.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 0.7f);
        }
        if ((p = Passives.find(player, Passive.SPELL_BREAK)) != null && player.hasEffect(PassiveEffects.SPELL_BREAK.get())) {
            player.removeEffect(PassiveEffects.SPELL_BREAK.get());
            Attribute holy = Magic.attribute("holy_spell_power");
            double power = holy == null ? 1 : player.getAttributeValue(holy);
            EXTRA_HITS.add(new ExtraHit(target, player, (float) (event.getAmount() * p.get("damage") * power)));
        }
    }

    private static void onSpellHit(LivingHurtEvent event, ServerPlayer player, LivingEntity target, PassiveState state, long now, ResourceLocation school) {
        ActivePassive p;
        if (school.equals(Magic.WIND) && (p = Passives.find(player, Passive.TAILWIND)) != null && !player.onGround() && !player.isInWater()) {
            boost(event, p.get("damage"));
        }
        if (school.equals(Magic.ICE) && (p = Passives.find(player, Passive.FROSTBITE)) != null
                && state.countHit(target.getUUID(), p.count("hits"), now, p.ticks("window_seconds"))) {
            if (Passives.isBoss(target)) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, p.ticks("boss_slow_seconds"), 1), player);
            } else {
                target.addEffect(new MobEffectInstance(PassiveEffects.ROOT.get(), p.ticks("root_seconds"), 0), player);
            }
        }
        if (school.equals(Magic.AQUA) && (p = Passives.find(player, Passive.SOAKED)) != null) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, p.ticks("slow_seconds"), 0), player);
        }
        if (school.equals(Magic.LIGHTNING) && (p = Passives.find(player, Passive.STATIC_CHARGE)) != null
                && player.hasEffect(PassiveEffects.STATIC_CHARGE.get())) {
            // 먼저 지워야 연쇄 피해가 다시 연쇄하지 않는다.
            player.removeEffect(PassiveEffects.STATIC_CHARGE.get());
            state.sprintTicks = 0;
            for (LivingEntity e : enemiesAround(player, target, p.get("range"), p.count("targets"))) {
                IronsPassives.chain(event.getSource(), player, e, (float) (event.getAmount() * p.get("damage")));
                spark(target, e);
            }
        }
    }

    /** center 주변의 적을 가까운 순서로 limit 명까지. */
    private static List<LivingEntity> enemiesAround(ServerPlayer player, LivingEntity center, double range, int limit) {
        return center.level().getEntitiesOfClass(LivingEntity.class, center.getBoundingBox().inflate(range),
                        e -> e != center && e.distanceToSqr(center) <= range * range && Party.isEnemy(player, e))
                .stream().sorted(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(center))).limit(limit).toList();
    }

    private static void spark(LivingEntity from, LivingEntity to) {
        if (from.level() instanceof ServerLevel level) {
            Vec3 a = from.getBoundingBox().getCenter();
            Vec3 step = to.getBoundingBox().getCenter().subtract(a).scale(1 / 12.0);
            for (int i = 0; i <= 12; i++) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, a.x + step.x * i, a.y + step.y * i, a.z + step.z * i, 2, 0.05, 0.05, 0.05, 0.01);
            }
        }
    }

    /** 대상이 보는 방향의 뒤쪽 120도 안에 있는가. */
    private static boolean isBehind(LivingEntity attacker, LivingEntity target) {
        Vec3 look = Vec3.directionFromRotation(0, target.getYHeadRot());
        Vec3 to = attacker.position().subtract(target.position()).multiply(1, 0, 1);
        return to.lengthSqr() > 1e-4 && look.dot(to.normalize()) < -0.5;
    }

    /** 눈에서 대상의 몸까지 가장 가까운 거리. */
    private static double distance(LivingEntity attacker, LivingEntity target) {
        Vec3 eye = attacker.getEyePosition();
        AABB b = target.getBoundingBox();
        double x = Math.max(0, Math.max(b.minX - eye.x, eye.x - b.maxX));
        double y = Math.max(0, Math.max(b.minY - eye.y, eye.y - b.maxY));
        double z = Math.max(0, Math.max(b.minZ - eye.z, eye.z - b.maxZ));
        return Math.sqrt(x * x + y * y + z * z);
    }

    private static boolean isScythe(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (stack.is(Passives.SCYTHES) || id != null && id.getPath().contains("scythe")) {
            return true;
        }
        // Brutality 의 낫은 이름에 scythe 가 없는 것도 있다 (BrutalityScytheItem).
        for (Class<?> c = stack.getItem().getClass(); c != null; c = c.getSuperclass()) {
            if (c.getSimpleName().endsWith("ScytheItem")) {
                return true;
            }
        }
        return false;
    }

    /** 추가 피해는 무적 시간에 막히지 않도록 틱 끝에 따로 준다. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || EXTRA_HITS.isEmpty()) {
            return;
        }
        List<ExtraHit> hits = new ArrayList<>(EXTRA_HITS);
        EXTRA_HITS.clear();
        for (ExtraHit h : hits) {
            if (!h.target.isAlive() || h.player.isRemoved() || h.target.level() != h.player.level()) {
                continue;
            }
            DamageSource source = h.player.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(HOLY)
                    .map(type -> new DamageSource(type, h.player))
                    .orElseGet(() -> h.player.damageSources().indirectMagic(h.player, h.player));
            int invulnerable = h.target.invulnerableTime;
            h.target.invulnerableTime = 0;
            h.target.hurt(source, h.amount);
            h.target.invulnerableTime = invulnerable;
            if (h.target.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.END_ROD, h.target.getX(), h.target.getY(0.6), h.target.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
            }
        }
    }

    // ------------------------------------------------------------------ 치명타 (일도)

    static boolean strikeReady(ServerPlayer player, ActivePassive p, PassiveState state, long now) {
        return player.getOffhandItem().isEmpty() && now - state.lastAttack >= p.ticks("seconds");
    }

    /** Brutality 가 치명타를 정한 뒤에 덮어쓴다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCrit(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ActivePassive p = Passives.find(player, Passive.ONE_STRIKE);
        if (p == null) {
            return;
        }
        PassiveState state = Passives.state(player);
        long now = Passives.now(player);
        // 한 번 휘둘러 여럿을 맞히면 모두 치명타.
        if (state.critTick == now || strikeReady(player, p, state, now)) {
            state.critTick = now;
            if (event.getResult() != Event.Result.ALLOW) {
                event.setResult(Event.Result.ALLOW);
                Attribute crit = ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("brutality", "critical_strike_damage"));
                float damage = crit == null || player.getAttribute(crit) == null ? 1.5f : (float) player.getAttributeValue(crit);
                event.setDamageModifier(Math.max(damage, event.getOldDamageModifier()));
            }
        }
        state.lastAttack = now;
    }

    // ------------------------------------------------------------------ 받는 피해

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onTakeDamage(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0) {
            return;
        }
        ActivePassive p;
        Entity attacker = event.getSource().getEntity();
        if (attacker != null && attacker.getType().is(Passives.SHADOW_MOBS) && (p = Passives.find(player, Passive.UNDYING_LANTERN)) != null) {
            boost(event, -p.get("shadow_reduction"));
        }
        if ((p = Passives.find(player, Passive.SPELL_BREAK)) != null && attacker != player && Magic.isMagic(event.getSource())) {
            Passives.show(player, PassiveEffects.SPELL_BREAK, p.ticks("seconds"), 0);
        }
    }

    /** 방어력 계산이 끝난 피해를 소환수와 나눈다. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onFinalDamage(LivingDamageEvent event) {
        if (!Magic.LOADED || !(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        ActivePassive p = Passives.find(player, Passive.SOUL_TETHER);
        LivingEntity summon = p == null ? null : IronsPassives.nearestSummon(player, p.get("range"));
        if (summon == null) {
            return;
        }
        float share = (float) (event.getAmount() * p.get("share"));
        event.setAmount(event.getAmount() - share);
        summon.invulnerableTime = 0;
        summon.hurt(player.damageSources().generic(), share);
    }

    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getBlockedDamage() <= 0) {
            return;
        }
        ActivePassive p = Passives.find(player, Passive.OATH_OF_LIGHT);
        PassiveState state = Passives.state(player);
        long now = Passives.now(player);
        if (p == null || now < state.oathReadyAt) {
            return;
        }
        state.oathReadyAt = now + cooldown(p);
        // 흡수 효과 한 단계가 체력 4 (2칸).
        int level = Math.max(1, (int) Math.round(p.get("absorption") / 4));
        for (ServerPlayer ally : Party.near(player, p.get("range"), true)) {
            ally.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, p.ticks("seconds"), level - 1), player);
            ally.serverLevel().sendParticles(ParticleTypes.END_ROD, ally.getX(), ally.getY(0.5), ally.getZ(), 12, 0.4, 0.5, 0.4, 0.02);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.5f, 1.6f);
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Passives.find(player, Passive.TAILWIND) != null) {
            event.setCanceled(true);
        }
    }

    /** 직업 파일의 "cooldown" 이 있으면 그 값, 없으면 기본값. */
    private static int cooldown(ActivePassive p) {
        return p.info().cooldownTicks() > 0 ? p.info().cooldownTicks() : p.ticks("cooldown");
    }

    // ------------------------------------------------------------------ 처치와 죽음

    private static final String REVIVE_READY_AT = "soulReviveReadyAt";

    /** 영혼 10개로 죽음을 피한다. 다른 모드가 죽음을 처리하기 전에. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFatalHit(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        ActivePassive p = Passives.find(player, Passive.SOUL_HARVEST);
        if (p == null || Passives.stacks(player, PassiveEffects.SOULS) < p.count("max_souls")) {
            return;
        }
        // 재접속으로 쿨타임을 없앨 수 없도록 저장한다.
        long time = player.server.overworld().getGameTime();
        if (time < PlayerClassData.getTime(player, REVIVE_READY_AT)) {
            return;
        }
        PlayerClassData.setTime(player, REVIVE_READY_AT, time + cooldown(p));
        event.setCanceled(true);
        player.removeEffect(PassiveEffects.SOULS.get());
        player.setHealth(Math.max(1, (float) (player.getMaxHealth() * p.get("revive_health"))));
        player.invulnerableTime = 20;
        player.serverLevel().sendParticles(ParticleTypes.SOUL, player.getX(), player.getY(0.5), player.getZ(), 40, 0.5, 0.8, 0.5, 0.08);
        player.level().playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7f, 0.6f);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) {
            return;
        }
        ServerPlayer player = killer(event);
        if (player == null || player == dead) {
            return;
        }
        ActivePassive p;
        if ((p = Passives.find(player, Passive.BACKSTAB)) != null) {
            PassiveState state = Passives.state(player);
            long now = Passives.now(player);
            if (now >= state.stealthReadyAt) {
                state.stealthReadyAt = now + cooldown(p);
                state.stealthUsed = false;
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, p.ticks("invisible_seconds"), 0, false, false, true));
            }
        }
        if ((p = Passives.find(player, Passive.SOUL_HARVEST)) != null) {
            int souls = Math.min(p.count("max_souls"), Passives.stacks(player, PassiveEffects.SOULS) + 1);
            Passives.show(player, PassiveEffects.SOULS, -1, souls - 1);
        }
        if ((p = Passives.find(player, Passive.EMBERS)) != null && dead.isOnFire()) {
            for (LivingEntity e : enemiesAround(player, dead, p.get("range"), Integer.MAX_VALUE)) {
                e.setSecondsOnFire(p.count("fire_seconds"));
            }
            ((ServerLevel) dead.level()).sendParticles(ParticleTypes.FLAME, dead.getX(), dead.getY(0.5), dead.getZ(), 30, 1, 0.4, 1, 0.08);
        }
    }

    /** 직접 처치했거나, 불처럼 주인이 없는 피해로 죽었지만 마지막에 때린 플레이어. */
    @Nullable
    private static ServerPlayer killer(LivingDeathEvent event) {
        Entity e = event.getSource().getEntity();
        if (e == null) {
            e = event.getEntity().getKillCredit();
        }
        return e instanceof ServerPlayer p ? p : null;
    }

    // ------------------------------------------------------------------ 화살 (거점 사격)

    @SubscribeEvent
    public static void onArrowShot(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof AbstractArrow arrow) || !(arrow.getOwner() instanceof ServerPlayer player)) {
            return;
        }
        ActivePassive p = Passives.find(player, Passive.ENTRENCHED);
        if (p != null && player.hasEffect(PassiveEffects.ENTRENCHED.get())) {
            arrow.setPierceLevel((byte) Math.min(127, arrow.getPierceLevel() + p.count("pierce")));
        }
    }
}
