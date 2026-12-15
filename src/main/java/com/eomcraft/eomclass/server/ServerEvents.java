package com.eomcraft.eomclass.server;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.config.ClassConfig;
import com.eomcraft.eomclass.data.ClassRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EomClass.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ServerEvents {
    private ServerEvents() {
    }

    /** 서버 시작과 /reload 때 직업 파일을 다시 읽는다. */
    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener((ResourceManagerReloadListener) rm -> ClassRegistry.load());
    }

    /** 접속하는 플레이어 한 명 (player != null) 또는 /reload 뒤 전원 (player == null). */
    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) {
            ClassManager.syncClasses(event.getPlayer());
        } else {
            ClassManager.afterReload(event.getPlayerList().getServer());
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        ClassCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ClassManager.onJoin(player);
            if (player.hasPermissions(2) && !ClassRegistry.problems().isEmpty()) {
                ClassManager.notifyProblems(player, ClassRegistry.problems());
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ClassManager.onLeave(player);
        }
    }

    /** 리스폰하면 새 엔티티가 만들어지므로 능력치를 다시 붙인다. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ClassManager.reapplyAttributes(player);
            if (!event.isEndConquered()) {
                player.setHealth(player.getMaxHealth());
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        ClassManager.tickPending(player);
        if (ClassConfig.PROTECTION_ENABLED.get() && ClassManager.isChoosing(player)) {
            protect(player);
        }
    }

    private static void protect(ServerPlayer player) {
        if (ClassConfig.PROTECTION_CLEAR_FIRE.get() && player.getRemainingFireTicks() > 0) {
            player.clearFire();
        }
        if (ClassConfig.PROTECTION_RESET_FALL.get()) {
            player.resetFallDistance();
        }
        if (ClassConfig.PROTECTION_KEEP_AIR.get()) {
            player.setAirSupply(player.getMaxAirSupply());
        }
        if (ClassConfig.PROTECTION_KEEP_FOOD.get()) {
            player.getFoodData().setFoodLevel(20);
        }
        if (ClassConfig.PROTECTION_KEEP_HEALTH.get() && player.getHealth() < player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && ClassConfig.PROTECTION_ENABLED.get()
                && ClassConfig.PROTECTION_BLOCK_DAMAGE.get()
                && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && ClassManager.isChoosing(player)) {
            event.setCanceled(true);
        }
    }
}
