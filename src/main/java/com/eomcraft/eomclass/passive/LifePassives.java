package com.eomcraft.eomclass.passive;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.data.ActivePassive;
import com.eomcraft.eomclass.data.Passive;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingBreatheEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 물약, 음식, 물속. 광부와 농부의 추가 드롭은 {@link PassiveLootModifier}. */
@Mod.EventBusSubscriber(modid = EomClass.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LifePassives {
    private LifePassives() {
    }

    @SubscribeEvent
    public static void onFinishUsing(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // 이벤트의 아이템은 먹기 전의 복사본이다.
        ItemStack stack = event.getItem();
        ActivePassive p;
        if (stack.getItem() instanceof PotionItem && (p = Passives.find(player, Passive.ELIXIR_MASTERY)) != null) {
            for (MobEffectInstance e : PotionUtils.getMobEffects(stack)) {
                if (!e.getEffect().isInstantenous() && !e.isInfiniteDuration() && e.getEffect().getCategory() != MobEffectCategory.HARMFUL) {
                    player.addEffect(scaled(e, 1 + p.get("duration")));
                }
            }
        }
        FoodProperties food = stack.getFoodProperties(player);
        if (food != null && (p = Passives.find(player, Passive.HEARTY_MEAL)) != null) {
            double share = p.get("share");
            for (ServerPlayer ally : Party.near(player, p.get("range"), false)) {
                ally.getFoodData().eat(Mth.ceil(food.getNutrition() * share), food.getSaturationModifier());
                for (Pair<MobEffectInstance, Float> e : food.getEffects()) {
                    if (e.getFirst().getEffect().getCategory() != MobEffectCategory.HARMFUL && player.getRandom().nextFloat() < e.getSecond()) {
                        ally.addEffect(scaled(e.getFirst(), share), player);
                    }
                }
                ally.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, ally.getX(), ally.getY(0.7), ally.getZ(), 6, 0.4, 0.4, 0.4, 0);
            }
        }
    }

    private static MobEffectInstance scaled(MobEffectInstance e, double factor) {
        int duration = e.isInfiniteDuration() || e.getEffect().isInstantenous() ? e.getDuration() : Math.max(1, (int) (e.getDuration() * factor));
        return new MobEffectInstance(e.getEffect(), duration, e.getAmplifier(), e.isAmbient(), e.isVisible(), e.showIcon());
    }

    // ------------------------------------------------------------------ 투척 물약

    /** 바닐라 범위(4칸) 바깥까지 물약을 뿌린다. 안쪽은 지속시간이 늘어나는 만큼만 덮어쓴다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPotionHit(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion potion) || potion.level().isClientSide
                || !(potion.getOwner() instanceof ServerPlayer player) || event.getRayTraceResult().getType() == HitResult.Type.MISS
                || !potion.getItem().is(Items.SPLASH_POTION)) {
            return;
        }
        ActivePassive p = Passives.find(player, Passive.ELIXIR_MASTERY);
        List<MobEffectInstance> effects = PotionUtils.getMobEffects(potion.getItem());
        if (p == null || effects.isEmpty()) {
            return;
        }
        double scale = 1 + p.get("splash_range");
        double range = 4 * scale;
        var direct = event.getRayTraceResult() instanceof EntityHitResult hit ? hit.getEntity() : null;
        var vanillaBox = potion.getBoundingBox().inflate(4, 2, 4);
        for (LivingEntity e : potion.level().getEntitiesOfClass(LivingEntity.class, potion.getBoundingBox().inflate(range, 2 * scale, range), LivingEntity::isAffectedByPotions)) {
            double d = Math.sqrt(potion.distanceToSqr(e));
            if (e == direct || d >= range) {
                continue;
            }
            boolean vanillaHits = d < 4 && e.getBoundingBox().intersects(vanillaBox);
            double strength = 1 - d / range;
            for (MobEffectInstance effect : effects) {
                if (effect.getEffect().isInstantenous()) {
                    if (!vanillaHits) {
                        effect.getEffect().applyInstantenousEffect(potion, player, e, effect.getAmplifier(), strength);
                    }
                } else if (effect.isInfiniteDuration() || effect.getDuration() * strength > 20) {
                    e.addEffect(scaled(effect, strength), player);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onCloud(EntityJoinLevelEvent event) {
        // 다른 모드의 장판(하위 클래스)은 건드리지 않는다.
        if (event.loadedFromDisk() || event.getLevel().isClientSide() || event.getEntity().getClass() != AreaEffectCloud.class) {
            return;
        }
        AreaEffectCloud cloud = (AreaEffectCloud) event.getEntity();
        ActivePassive p = cloud.getOwner() instanceof ServerPlayer player ? Passives.find(player, Passive.ELIXIR_MASTERY) : null;
        if (p != null) {
            float scale = (float) (1 + p.get("splash_range"));
            cloud.setRadius(cloud.getRadius() * scale);
            cloud.setRadiusPerTick(cloud.getRadiusPerTick() * scale);
        }
    }

    // ------------------------------------------------------------------ 물속 (클라이언트에서도 계산해야 공기 방울과 채굴이 맞는다)

    @SubscribeEvent
    public static void onBreathe(LivingBreatheEvent event) {
        if (!event.canBreathe() && event.getEntity() instanceof Player player && player.isEyeInFluid(FluidTags.WATER)
                && Passives.find(player, Passive.WATER_LIFE) != null) {
            event.setCanBreathe(true);
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (!player.isInWater() || Passives.find(player, Passive.WATER_LIFE) == null) {
            return;
        }
        // 바닐라가 나눈 만큼 되돌린다: 물속 ÷5, 떠 있으면 ÷5.
        float speed = event.getNewSpeed();
        if (player.isEyeInFluid(FluidTags.WATER) && !EnchantmentHelper.hasAquaAffinity(player)) {
            speed *= 5;
        }
        if (!player.onGround()) {
            speed *= 5;
        }
        event.setNewSpeed(speed);
    }
}
