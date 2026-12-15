package com.eomcraft.eomclass.compat;

import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/** Curios 장신구 칸 (선택 의존성). Curios 가 없으면 항상 false. */
public final class CuriosCompat {
    private CuriosCompat() {
    }

    /** 비어 있는 해당 슬롯에 장착한다. 슬롯이 없거나, 꽉 찼거나, 맞지 않는 아이템이면 false. */
    public static boolean equip(LivingEntity entity, String slot, ItemStack stack) {
        return ModList.get().isLoaded("curios") && Impl.equip(entity, slot, stack);
    }

    /** 꽉 찬 슬롯에서 뺄 수 있는 장신구 하나와 바꿔 장착하고, 빼낸 것을 돌려준다. 못 바꾸면 null. */
    @Nullable
    public static ItemStack swap(LivingEntity entity, String slot, ItemStack stack) {
        return ModList.get().isLoaded("curios") ? Impl.swap(entity, slot, stack) : null;
    }

    public static boolean isEquipped(LivingEntity entity, Item item) {
        return ModList.get().isLoaded("curios") && Impl.isEquipped(entity, item);
    }

    /** 해당 슬롯에 낀 이 아이템을 없앤다. */
    public static void removeEquipped(LivingEntity entity, String slot, Item item) {
        if (ModList.get().isLoaded("curios")) {
            Impl.removeEquipped(entity, slot, item);
        }
    }

    /** Curios 클래스는 여기서만 불러서, 모드가 없어도 로드 오류가 나지 않게 한다. */
    private static final class Impl {
        static boolean equip(LivingEntity entity, String slot, ItemStack stack) {
            return CuriosApi.getCuriosInventory(entity).resolve()
                    .flatMap(inv -> inv.getStacksHandler(slot))
                    .map(handler -> {
                        IDynamicStackHandler stacks = handler.getStacks();
                        for (int i = 0; i < stacks.getSlots(); i++) {
                            if (stacks.getStackInSlot(i).isEmpty()
                                    && CuriosApi.isStackValid(new SlotContext(slot, entity, i, false, true), stack)) {
                                stacks.setStackInSlot(i, stack);
                                return true;
                            }
                        }
                        return false;
                    }).orElse(false);
        }

        @Nullable
        static ItemStack swap(LivingEntity entity, String slot, ItemStack stack) {
            return CuriosApi.getCuriosInventory(entity).resolve()
                    .flatMap(inv -> inv.getStacksHandler(slot))
                    .map(handler -> {
                        IDynamicStackHandler stacks = handler.getStacks();
                        for (int i = 0; i < stacks.getSlots(); i++) {
                            SlotContext ctx = new SlotContext(slot, entity, i, false, true);
                            ItemStack worn = stacks.getStackInSlot(i);
                            boolean removable = CuriosApi.getCurio(worn).map(c -> c.canUnequip(ctx)).orElse(true);
                            if (removable && CuriosApi.isStackValid(ctx, stack)) {
                                ItemStack out = worn.copy();
                                stacks.setStackInSlot(i, stack);
                                return out;
                            }
                        }
                        return null;
                    }).orElse(null);
        }

        static boolean isEquipped(LivingEntity entity, Item item) {
            return CuriosApi.getCuriosInventory(entity).resolve().map(inv -> inv.isEquipped(item)).orElse(false);
        }

        static void removeEquipped(LivingEntity entity, String slot, Item item) {
            CuriosApi.getCuriosInventory(entity).resolve().ifPresent(inv -> {
                for (SlotResult r : inv.findCurios(item)) {
                    if (slot.equals(r.slotContext().identifier())) {
                        inv.setEquippedCurio(slot, r.slotContext().index(), ItemStack.EMPTY);
                    }
                }
            });
        }
    }
}
