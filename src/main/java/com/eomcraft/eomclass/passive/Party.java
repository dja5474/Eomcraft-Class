package com.eomcraft.eomclass.passive;

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

/** 아군 = Eomcraft-Tweaks 파티(내부는 FTB Teams 파티)의 팀원. */
public final class Party {
    private Party() {
    }

    private static final boolean LOADED = ModList.get().isLoaded("ftbteams");

    public static boolean isAlly(Player player, UUID other) {
        return player.getUUID().equals(other) || LOADED && Ftb.sameParty(player.getUUID(), other);
    }

    /** 같은 차원, range 칸 안의 살아 있는 팀원. self 면 자신도 넣는다. */
    public static List<ServerPlayer> near(ServerPlayer player, double range, boolean self) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : player.serverLevel().players()) {
            if (p == player ? self : p.isAlive() && !p.isSpectator() && p.distanceToSqr(player) <= range * range && isAlly(player, p.getUUID())) {
                out.add(p);
            }
        }
        return out;
    }

    /** 범위 효과를 줘도 되는 적: 몬스터이거나 아군을 노리는 몹. 플레이어와 아군의 소환수·펫은 뺀다. */
    public static boolean isEnemy(ServerPlayer player, LivingEntity e) {
        if (!e.isAlive() || e instanceof Player) {
            return false;
        }
        UUID owner = null;
        if (e instanceof OwnableEntity o) {
            owner = o.getOwnerUUID();
        } else if (e instanceof TraceableEntity t && t.getOwner() != null) {
            owner = t.getOwner().getUUID();
        }
        if (owner == null) {
            Entity summoner = Magic.summoner(e);
            owner = summoner == null ? null : summoner.getUUID();
        }
        if (owner != null && isAlly(player, owner)) {
            return false;
        }
        return e instanceof Enemy || e instanceof Mob m && m.getTarget() instanceof Player t && isAlly(player, t.getUUID());
    }

    private static final class Ftb {
        static boolean sameParty(UUID a, UUID b) {
            return FTBTeamsAPI.api().isManagerLoaded()
                    && FTBTeamsAPI.api().getManager().getTeamForPlayerID(a).filter(Team::isPartyTeam).map(t -> t.getMembers().contains(b)).orElse(false);
        }
    }
}
