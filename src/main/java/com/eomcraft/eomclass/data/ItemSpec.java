package com.eomcraft.eomclass.data;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 아이템 문자열: {@code namespace:item}, 선택적으로 {@code {nbt}}, 선택적으로 {@code =count}.
 * 예) {@code minecraft:bread=5}, {@code minecraft:stone_pickaxe{Enchantments:[{id:"minecraft:unbreaking",lvl:3s}]}=1}
 */
public final class ItemSpec {
    private ItemSpec() {
    }

    /** 잘못된 문자열이면 {@link ItemStack#EMPTY}. */
    public static ItemStack parse(String spec) {
        try {
            return parseOrThrow(spec);
        } catch (IllegalArgumentException e) {
            return ItemStack.EMPTY;
        }
    }

    /** 문제가 있으면 {@link IllegalArgumentException} (메시지는 로그용). */
    public static ItemStack parseOrThrow(String spec) {
        if (spec == null) {
            return ItemStack.EMPTY;
        }
        String s = spec.trim();
        if (s.isEmpty()) {
            return ItemStack.EMPTY;
        }

        int count = 1;
        int nbtStart = s.indexOf('{');
        int nbtEnd = s.lastIndexOf('}');
        int eq = s.lastIndexOf('=');
        if (eq > nbtEnd) {
            String countText = s.substring(eq + 1).trim();
            try {
                count = Integer.parseInt(countText);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("bad count '" + countText + "' in '" + spec + "'");
            }
            s = s.substring(0, eq).trim();
        }

        String id = s;
        CompoundTag tag = null;
        if (nbtStart >= 0 && nbtEnd > nbtStart) {
            id = s.substring(0, nbtStart).trim();
            String snbt = s.substring(nbtStart, Math.min(s.length(), nbtEnd + 1));
            try {
                tag = TagParser.parseTag(snbt);
            } catch (CommandSyntaxException e) {
                throw new IllegalArgumentException("bad nbt in '" + spec + "': " + e.getMessage());
            }
        }

        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) {
            throw new IllegalArgumentException("bad item id '" + id + "'");
        }
        Item item = ForgeRegistries.ITEMS.getValue(rl);
        if (item == null || item == Items.AIR) {
            throw new IllegalArgumentException("unknown item '" + id + "'");
        }
        ItemStack stack = new ItemStack(item, Math.max(1, count));
        if (tag != null) {
            stack.setTag(tag);
        }
        return stack;
    }
}
