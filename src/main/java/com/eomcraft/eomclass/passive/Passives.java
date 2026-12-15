package com.eomcraft.eomclass.passive;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.client.ClientPassives;
import com.eomcraft.eomclass.data.ActivePassive;
import com.eomcraft.eomclass.data.ClassDefinition;
import com.eomcraft.eomclass.data.ClassRegistry;
import com.eomcraft.eomclass.data.Passive;
import com.eomcraft.eomclass.server.PlayerClassData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.Tags;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 패시브 조회와 공용 도구. */
public final class Passives {
    private Passives() {
    }

    private static final String MODIFIER_NAME = "eomcraft_class_passive";
    private static final Map<UUID, PassiveState> STATES = new HashMap<>();

    private static final TagKey<EntityType<?>> TWEAKS_BOSSES = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("eomcraft_tweaks", "bosses"));
    /** 등불지기가 피해를 덜 받는 적. */
    static final TagKey<EntityType<?>> SHADOW_MOBS = TagKey.create(Registries.ENTITY_TYPE, id("shadow"));
    static final TagKey<Item> SCYTHES = TagKey.create(Registries.ITEM, id("scythes"));
    static final TagKey<Item> HAND_LIGHTS = TagKey.create(Registries.ITEM, id("hand_lights"));
    static final TagKey<Block> REPAIR_STATIONS = TagKey.create(Registries.BLOCK, id("repair_stations"));

    private static ResourceLocation id(String path) {
        return new ResourceLocation(EomClass.MOD_ID, path);
    }

    /** 서버와 클라이언트(내 캐릭터) 양쪽에서 쓸 수 있다. */
    @Nullable
    public static ActivePassive find(@Nullable Entity entity, Passive type) {
        if (entity instanceof ServerPlayer player) {
            ClassDefinition def = ClassRegistry.get(PlayerClassData.getClassId(player));
            return def == null ? null : def.passive(type);
        }
        if (entity instanceof Player player && player.level().isClientSide) {
            return ClientPassives.find(player, type);
        }
        return null;
    }

    static long now(ServerPlayer player) {
        return player.server.getTickCount();
    }

    static PassiveState state(ServerPlayer player) {
        String classId = PlayerClassData.getClassId(player);
        PassiveState s = STATES.get(player.getUUID());
        if (s == null || !s.classId.equals(classId)) {
            if (s != null) {
                clear(player);
            }
            s = new PassiveState(classId, now(player));
            STATES.put(player.getUUID(), s);
        }
        return s;
    }

    static void forget(ServerPlayer player) {
        STATES.remove(player.getUUID());
    }

    static void forgetAll() {
        STATES.clear();
    }

    /** 직업이 바뀌었을 때: 이전 패시브가 남긴 표시와 능력치를 지운다. */
    private static void clear(ServerPlayer player) {
        for (RegistryObject<MobEffect> e : PassiveEffects.INDICATORS) {
            player.removeEffect(e.get());
        }
        for (Attribute attr : ForgeRegistries.ATTRIBUTES.getValues()) {
            AttributeInstance inst = player.getAttribute(attr);
            if (inst == null) {
                continue;
            }
            List<UUID> remove = new ArrayList<>();
            for (AttributeModifier m : inst.getModifiers()) {
                if (MODIFIER_NAME.equals(m.getName())) {
                    remove.add(m.getId());
                }
            }
            remove.forEach(inst::removeModifier);
        }
    }

    /** 상황에 따라 변하는 능력치. amount 가 0 이면 뗀다. */
    static void modifier(ServerPlayer player, @Nullable Attribute attr, Passive type, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = attr == null ? null : player.getAttribute(attr);
        if (inst == null) {
            return;
        }
        UUID uuid = UUID.nameUUIDFromBytes(("eomcraft_class:passive:" + type.id).getBytes());
        AttributeModifier old = inst.getModifier(uuid);
        if (old != null && Math.abs(old.getAmount() - amount) < 1e-6) {
            return;
        }
        if (old != null) {
            inst.removeModifier(uuid);
        }
        if (Math.abs(amount) > 1e-6) {
            inst.addTransientModifier(new AttributeModifier(uuid, MODIFIER_NAME, amount, op));
        }
    }

    /** 표시용 효과를 건다. ticks 가 -1 이면 무한. */
    static void show(ServerPlayer player, RegistryObject<MobEffect> effect, int ticks, int amplifier) {
        player.addEffect(new MobEffectInstance(effect.get(), ticks, amplifier, false, false, true));
    }

    /** 조건에 맞춰 무한 표시를 켜고 끈다. */
    static void toggle(ServerPlayer player, RegistryObject<MobEffect> effect, boolean on) {
        if (on == player.hasEffect(effect.get())) {
            return;
        }
        if (on) {
            show(player, effect, -1, 0);
        } else {
            player.removeEffect(effect.get());
        }
    }

    /** 걸린 단계 수 (없으면 0). */
    static int stacks(ServerPlayer player, RegistryObject<MobEffect> effect) {
        MobEffectInstance e = player.getEffect(effect.get());
        return e == null ? 0 : e.getAmplifier() + 1;
    }

    static boolean isBoss(Entity e) {
        return e.getType().is(TWEAKS_BOSSES) || e.getType().is(Tags.EntityTypes.BOSSES);
    }

    static double missingHealth(ServerPlayer player) {
        return Math.max(0, Math.min(1, 1 - player.getHealth() / player.getMaxHealth()));
    }
}
