package com.eomcraft.eomclass.client;

import com.eomcraft.eomclass.data.ActivePassive;
import com.eomcraft.eomclass.data.ClassDefinition;
import com.eomcraft.eomclass.data.Passive;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** 클라이언트는 내 직업만 안다. */
public final class ClientPassives {
    private ClientPassives() {
    }

    @Nullable
    public static ActivePassive find(Player player, Passive type) {
        ClassDefinition def = player == Minecraft.getInstance().player ? ClientClassState.currentClass() : null;
        return def == null ? null : def.passive(type);
    }

    /** 위험 감지: 웅크린 정찰병에게만 적의 윤곽이 보인다. */
    public static boolean senses(Entity e) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !player.isShiftKeyDown() || !(e instanceof Enemy) || !e.isAlive()) {
            return false;
        }
        ActivePassive p = find(player, Passive.DANGER_SENSE);
        return p != null && e.distanceToSqr(player) <= p.get("range") * p.get("range");
    }
}
