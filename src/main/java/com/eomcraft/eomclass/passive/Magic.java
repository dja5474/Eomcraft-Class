package com.eomcraft.eomclass.passive;

import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Iron's Spells 가 없어도 부를 수 있는 창구. 실제 처리는 {@link IronsPassives}. */
public final class Magic {
    private Magic() {
    }

    public static final boolean LOADED = ModList.get().isLoaded("irons_spellbooks");

    public static final ResourceLocation ICE = new ResourceLocation("irons_spellbooks", "ice");
    public static final ResourceLocation LIGHTNING = new ResourceLocation("irons_spellbooks", "lightning");
    public static final ResourceLocation WIND = new ResourceLocation("wind_spellbooks", "wind");
    public static final ResourceLocation AQUA = new ResourceLocation("traveloptics", "aqua");

    /** Iron's Spells 주문 피해면 그 속성, 아니면 null. */
    @Nullable
    public static ResourceLocation school(DamageSource source) {
        return LOADED ? IronsPassives.school(source) : null;
    }

    @Nullable
    public static Entity summoner(Entity e) {
        return LOADED ? IronsPassives.summoner(e) : null;
    }

    public static boolean isMagic(DamageSource source) {
        if (school(source) != null || source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
            return true;
        }
        return source.typeHolder().unwrapKey().map(ResourceKey::location).map(id -> id.getNamespace().equals("spell_power") || id.getPath().endsWith("_magic")).orElse(false);
    }

    @Nullable
    public static Attribute attribute(String path) {
        return ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("irons_spellbooks", path));
    }
}
