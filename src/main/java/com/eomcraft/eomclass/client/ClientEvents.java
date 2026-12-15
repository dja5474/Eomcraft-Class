package com.eomcraft.eomclass.client;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.client.screen.ClassSelectScreen;
import com.eomcraft.eomclass.client.screen.RingSelectScreen;
import com.eomcraft.eomclass.network.Network;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class ClientEvents {
    private ClientEvents() {
    }

    public static final KeyMapping OPEN_MENU = new KeyMapping("key.eomcraft_class.menu", KeyConflictContext.IN_GAME,
            InputConstants.UNKNOWN, "key.categories.eomcraft_class");

    @Mod.EventBusSubscriber(modid = EomClass.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        private ModBus() {
        }

        @SubscribeEvent
        public static void onKeys(RegisterKeyMappingsEvent event) {
            event.register(OPEN_MENU);
        }

        @SubscribeEvent
        public static void onOverlays(RegisterGuiOverlaysEvent event) {
            event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "skills", SkillHud.INSTANCE);
        }
    }

    @Mod.EventBusSubscriber(modid = EomClass.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ForgeBus {
        private ForgeBus() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) {
                return;
            }
            SkillHud.clientTick();
            while (OPEN_MENU.consumeClick()) {
                Network.toServer(new Network.OpenMenu());
            }
            // 직업을 고르기 전에는 다른 창(일시 정지 메뉴 등)을 닫으면 다시 연다.
            if (ClientClassState.mustChoose() && mc.screen == null && !ClientClassState.selectable().isEmpty()) {
                mc.setScreen(new ClassSelectScreen());
            } else if (ClientClassState.mustChooseRing() && mc.screen == null) {
                mc.setScreen(new RingSelectScreen());
            }
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientClassState.reset();
            SkillHud.reset();
        }
    }
}
