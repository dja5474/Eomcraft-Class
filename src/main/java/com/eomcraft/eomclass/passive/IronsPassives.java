package com.eomcraft.eomclass.passive;

import com.eomcraft.eomclass.data.ActivePassive;
import com.eomcraft.eomclass.data.Passive;
import io.redspace.ironsspellbooks.api.events.SpellCooldownAddedEvent;
import io.redspace.ironsspellbooks.api.events.SpellHealEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Iron's Spells 가 있을 때만 불러오는 부분. {@link Magic#LOADED} 를 확인하고 쓴다. */
public final class IronsPassives {
    private IronsPassives() {
    }

    /** 지속 시전 주문은 10틱마다 시전 이벤트가 온다. 이보다 짧은 간격이면 같은 시전으로 본다. */
    private static final int SAME_CAST_TICKS = 12;

    @Nullable
    static ResourceLocation school(DamageSource source) {
        return source instanceof SpellDamageSource s && s.spell() != null ? s.spell().getSchoolType().getId() : null;
    }

    @Nullable
    static Entity summoner(Entity e) {
        return e instanceof IMagicSummon summon ? summon.getSummoner() : null;
    }

    static void chain(DamageSource original, ServerPlayer player, LivingEntity target, float amount) {
        if (original instanceof SpellDamageSource s) {
            target.hurt(SpellDamageSource.source(player, s.spell()), amount);
        }
    }

    @Nullable
    static LivingEntity nearestSummon(ServerPlayer player, double range) {
        LivingEntity best = null;
        double bestDist = range * range;
        for (UUID id : SummonManager.getSummons(player)) {
            if (player.serverLevel().getEntity(id) instanceof LivingEntity e && e.isAlive() && e.distanceToSqr(player) <= bestDist) {
                best = e;
                bestDist = e.distanceToSqr(player);
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ 시전

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCast(SpellOnCastEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        PassiveState state = Passives.state(player);
        long now = Passives.now(player);
        boolean sameCast = event.getSpellId().equals(state.lastSpell) && now - state.lastSpellTick <= SAME_CAST_TICKS;
        state.lastSpell = event.getSpellId();
        state.lastSpellTick = now;

        ActivePassive p;
        if ((p = Passives.find(player, Passive.SPELL_SWORD)) != null) {
            Attribute power = Magic.attribute("spell_power");
            state.swordPower = (power == null ? 1 : player.getAttributeValue(power)) * event.getSchoolType().getPowerFor(player);
            Passives.show(player, PassiveEffects.SPELL_SWORD, p.ticks("seconds"), 0);
        }
        if (!sameCast && player.onGround() && (p = Passives.find(player, Passive.STONE_SHELL)) != null) {
            int stacks = Math.min(p.count("max_stacks"), Passives.stacks(player, PassiveEffects.STONE_SHELL) + 1);
            Passives.show(player, PassiveEffects.STONE_SHELL, p.ticks("seconds"), stacks - 1);
        }
        payWithHealth(player, event);
    }

    /** 피의 계약: 모자란 마나만큼 체력을 낸다. 마나는 Iron's Spells 가 0 까지 깎는다. */
    private static void payWithHealth(ServerPlayer player, SpellOnCastEvent event) {
        ActivePassive p = Passives.find(player, Passive.BLOOD_PACT);
        if (p == null || player.isCreative() || !event.getCastSource().consumesMana()) {
            return;
        }
        MagicData data = MagicData.getPlayerMagicData(player);
        if (data.getPlayerRecasts().hasRecastForSpell(event.getSpellId())) {
            return;
        }
        float missing = event.getManaCost() - data.getMana();
        if (missing > 0) {
            player.setHealth(Math.max(1, player.getHealth() - (float) (missing / p.get("mana_per_health"))));
        }
    }

    /** 모자란 마나를 체력으로 낼 수 있는가 (체력 1은 남겨야 한다). 믹스인에서 양쪽 다 부른다. */
    public static boolean canPayWithHealth(@Nullable Player player, float mana, float cost) {
        ActivePassive p = Passives.find(player, Passive.BLOOD_PACT);
        return p != null && player.getHealth() - (cost - mana) / p.get("mana_per_health") >= 1;
    }

    // ------------------------------------------------------------------ 공간 잔향

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTeleport(EntityTeleportEvent event) {
        if (event.isCanceled() || event instanceof EntityTeleportEvent.TeleportCommand || event instanceof EntityTeleportEvent.SpreadPlayersCommand
                || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ActivePassive p = Passives.find(player, Passive.SPACE_ECHO);
        if (p != null) {
            PassiveState state = Passives.state(player);
            state.echoBeforeTeleport = player.hasEffect(PassiveEffects.SPACE_ECHO.get());
            state.teleportTick = Passives.now(player);
            Passives.show(player, PassiveEffects.SPACE_ECHO, p.ticks("seconds"), 0);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onCooldown(SpellCooldownAddedEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getCastSource() == CastSource.SCROLL) {
            return;
        }
        ActivePassive p = Passives.find(player, Passive.SPACE_ECHO);
        if (p == null || !player.hasEffect(PassiveEffects.SPACE_ECHO.get())) {
            return;
        }
        PassiveState state = Passives.state(player);
        if (state.teleportTick == Passives.now(player)) {
            // 방금 순간이동한 주문 자신. 앞선 잔향이 있었으면 그것을 쓰고, 새 잔향은 남긴다.
            if (!state.echoBeforeTeleport) {
                return;
            }
        } else {
            player.removeEffect(PassiveEffects.SPACE_ECHO.get());
        }
        event.setEffectiveCooldown((int) (event.getEffectiveCooldown() * (1 - p.get("cooldown_reduction"))));
    }

    // ------------------------------------------------------------------ 넘치는 은총

    /** 치유 직전에 불린다. 넘칠 양의 일부를 흡수 체력으로 준다. */
    @SubscribeEvent
    public static void onHeal(SpellHealEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTargetEntity() instanceof Player target) || !Party.isAlly(player, target.getUUID())) {
            return;
        }
        ActivePassive p = Passives.find(player, Passive.OVERFLOWING_GRACE);
        if (p == null) {
            return;
        }
        float over = event.getHealAmount() - (target.getMaxHealth() - target.getHealth());
        float cap = (float) (target.getMaxHealth() * p.get("max_absorption"));
        float now = target.getAbsorptionAmount();
        if (over > 0 && now < cap) {
            target.setAbsorptionAmount(Math.min(cap, now + (float) (over * p.get("ratio"))));
        }
    }
}
