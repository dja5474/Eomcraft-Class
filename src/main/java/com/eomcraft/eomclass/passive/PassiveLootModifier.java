package com.eomcraft.eomclass.passive;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.data.ActivePassive;
import com.eomcraft.eomclass.data.Passive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 광부: 광석 추가 드롭. 농부: 다 자란 작물 +1. */
public final class PassiveLootModifier extends LootModifier {
    public static final Codec<PassiveLootModifier> CODEC = RecordCodecBuilder.create(i -> codecStart(i).apply(i, PassiveLootModifier::new));

    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, EomClass.MOD_ID);

    static {
        SERIALIZERS.register("passives", () -> CODEC);
    }

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }

    private PassiveLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state == null || loot.isEmpty() || !(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player)) {
            return loot;
        }
        ActivePassive p;
        if (state.is(Tags.Blocks.ORES) && (p = Passives.find(player, Passive.VEIN_SENSE)) != null && context.getRandom().nextDouble() < p.get("chance")) {
            // 섬세한 손길로 광석 블록 자체를 캐면 설치해서 무한히 불릴 수 있으므로 제외.
            Item self = state.getBlock().asItem();
            if (loot.stream().noneMatch(s -> s.is(self))) {
                loot.addAll(loot.stream().map(ItemStack::copy).toList());
            }
        }
        if (isRipeCrop(state) && (p = Passives.find(player, Passive.BOUNTIFUL_HARVEST)) != null && context.getRandom().nextDouble() < p.get("chance")) {
            Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
            ItemStack seed = origin == null ? ItemStack.EMPTY
                    : state.getBlock().getCloneItemStack(context.getLevel(), BlockPos.containing(origin), state);
            ItemStack crop = loot.stream().filter(s -> !s.isEmpty() && !s.is(seed.getItem())).findFirst().orElse(loot.get(0));
            loot.add(crop.copyWithCount(1));
        }
        return loot;
    }

    private static boolean isRipeCrop(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        if (!state.is(BlockTags.CROPS) && !(state.getBlock() instanceof NetherWartBlock) && !(state.getBlock() instanceof CocoaBlock)) {
            return false;
        }
        for (Property<?> prop : state.getProperties()) {
            if (prop instanceof IntegerProperty age && age.getName().equals("age")) {
                return state.getValue(age) == age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
            }
        }
        return false;
    }
}
