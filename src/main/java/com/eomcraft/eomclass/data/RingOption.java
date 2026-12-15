package com.eomcraft.eomclass.data;

import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/** 직업을 고른 뒤 나오는 반지 선택지. 화면에는 이 순서대로 나온다. */
public enum RingOption {
    VIRTUE("virtue", new ResourceLocation("covenant_of_the_seven", "virtue_ring")),
    CURSED("cursed", new ResourceLocation("enigmaticlegacy", "cursed_ring")),
    NONE("none", null);

    /** Curios 반지 슬롯 이름. */
    public static final String SLOT = "ring";

    public final String id;
    @Nullable
    private final ResourceLocation itemId;

    RingOption(String id, @Nullable ResourceLocation itemId) {
        this.id = id;
        this.itemId = itemId;
    }

    /** 반지를 넣어 주는 모드가 있는지. "없음" 은 항상 true. */
    public boolean available() {
        return itemId == null || ForgeRegistries.ITEMS.containsKey(itemId);
    }

    /** 장착할 반지. "없음" 이거나 모드가 없으면 null. */
    @Nullable
    public Item ring() {
        return itemId == null || !available() ? null : ForgeRegistries.ITEMS.getValue(itemId);
    }

    /** 화면에 그릴 아이콘. "없음" 은 방벽. */
    public ItemStack icon() {
        Item ring = ring();
        return new ItemStack(ring == null ? Items.BARRIER : ring);
    }

    @Nullable
    public static RingOption byId(String id) {
        for (RingOption o : values()) {
            if (o.id.equals(id)) {
                return o;
            }
        }
        return null;
    }

    public static List<RingOption> choices() {
        return Arrays.stream(values()).filter(RingOption::available).toList();
    }

    /** 고를 반지가 하나도 없으면(모드 없음) 반지 선택을 건너뛴다. */
    public static boolean anyRing() {
        return VIRTUE.available() || CURSED.available();
    }
}
