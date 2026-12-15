package com.eomcraft.eomclass.client;

import com.eomcraft.eomclass.compat.CuriosCompat;
import com.eomcraft.eomclass.data.ClassDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * 메뉴 카드에 그리는 가짜 플레이어. 내 UUID·스킨을 그대로 쓰고, 직업의 시작 장비를 입는다.
 * 월드에 추가하지 않으므로 다른 사람에게는 보이지 않는다.
 */
public final class PreviewPlayer extends RemotePlayer {
    public PreviewPlayer(ClientLevel level, ClassDefinition def) {
        super(level, Minecraft.getInstance().player.getGameProfile());
        // 모자·자켓 같은 스킨 겉 레이어 설정을 내 플레이어와 맞춘다.
        this.entityData.set(DATA_PLAYER_MODE_CUSTOMISATION,
                Minecraft.getInstance().player.getEntityData().get(DATA_PLAYER_MODE_CUSTOMISATION));
        this.setMainArm(Minecraft.getInstance().player.getMainArm());
        // 카메라에서 멀리 두어 이름표가 그려지지 않게 한다.
        this.setPos(0, -10000, 0);
        equip(def);
    }

    private void equip(ClassDefinition def) {
        setItemSlot(EquipmentSlot.MAINHAND, def.mainHandStack());
        setItemSlot(EquipmentSlot.OFFHAND, def.offHandStack());
        for (ItemStack armor : def.armorStacks()) {
            EquipmentSlot slot = LivingEntity.getEquipmentSlotForItem(armor);
            if (slot.getType() == EquipmentSlot.Type.ARMOR && getItemBySlot(slot).isEmpty()) {
                setItemSlot(slot, armor);
            }
        }
        for (ClassDefinition.SlotEntry e : def.slots) {
            ItemStack stack = e.stack();
            if (!stack.isEmpty()) {
                CuriosCompat.equip(this, e.slot(), stack);
            }
        }
    }

    @Override
    public boolean shouldShowName() {
        return false;
    }

    @Override
    public boolean isSpectator() {
        return false;
    }
}
