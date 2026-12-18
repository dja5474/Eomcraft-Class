package com.eomcraft.eomclass.server;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.compat.CuriosCompat;
import com.eomcraft.eomclass.config.ClassConfig;
import com.eomcraft.eomclass.data.ClassDefinition;
import com.eomcraft.eomclass.data.ClassRegistry;
import com.eomcraft.eomclass.data.RingOption;
import com.eomcraft.eomclass.network.Network;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

public final class ClassManager {
    private ClassManager() {
    }

    public static final String MODIFIER_NAME = "eomcraft_class";

    /** 접속 후 메뉴를 열기까지 남은 틱. */
    private static final Map<UUID, Integer> PENDING_OPEN = new ConcurrentHashMap<>();

    // ------------------------------------------------------------------ 상태

    private static boolean hasValidClass(ServerPlayer player) {
        return PlayerClassData.hasClass(player) && ClassRegistry.get(PlayerClassData.getClassId(player)) != null;
    }

    /** 직업이 없고 고를 직업이 있으면 메뉴를 꼭 띄워야 한다. */
    public static boolean needsClass(ServerPlayer player) {
        if (hasValidClass(player) || PlayerClassData.removed(player)) {
            return false;
        }
        return !ClassRegistry.selectable().isEmpty();
    }

    /** 직업을 고른 뒤 반지를 아직 안 골랐다. */
    public static boolean needsRing(ServerPlayer player) {
        return PlayerClassData.ringPending(player) && RingOption.anyRing() && hasValidClass(player);
    }

    /** 직업을 고를 때 반지도 함께 골라야 한다. */
    private static boolean ringNext(ServerPlayer player) {
        return RingOption.anyRing() && (PlayerClassData.ringPending(player) || PlayerClassData.getRing(player).isEmpty());
    }

    /** 직업이나 반지를 고르는 중 (무적). */
    public static boolean isChoosing(ServerPlayer player) {
        return needsClass(player) || needsRing(player);
    }

    public static boolean canChoose(ServerPlayer player) {
        return needsClass(player) || ClassConfig.ALLOW_RESELECTION.get() || player.hasPermissions(2);
    }

    public static void syncClasses(ServerPlayer player) {
        Network.toPlayer(player, new Network.SyncClasses(ClassRegistry.snapshot()));
    }

    public static void syncState(ServerPlayer player, boolean open) {
        syncState(player, open, false);
    }

    /** browse: 구경용으로 연다 (제목·선택 버튼 없음). 직업을 반드시 골라야 하면 무시된다. */
    public static void syncState(ServerPlayer player, boolean open, boolean browse) {
        boolean must = needsClass(player);
        // 접속 직후에는 openDelayTicks 가 지난 뒤에 반지 화면을 연다.
        boolean mustRing = needsRing(player) && !PENDING_OPEN.containsKey(player.getUUID());
        boolean browseOnly = open && browse && !must;
        Network.toPlayer(player, new Network.State(PlayerClassData.getClassId(player), must && open, open, canChoose(player), mustRing, ringNext(player), browseOnly));
    }

    /** 접속 직후 호출. 직업이나 반지를 골라야 하면 openDelayTicks 뒤에 메뉴를 연다. */
    public static void onJoin(ServerPlayer player) {
        reapplyAttributes(player);
        if (isChoosing(player)) {
            PENDING_OPEN.put(player.getUUID(), ClassConfig.OPEN_DELAY_TICKS.get());
        }
        syncState(player, false);
    }

    public static void onLeave(ServerPlayer player) {
        PENDING_OPEN.remove(player.getUUID());
    }

    public static void tickPending(ServerPlayer player) {
        Integer left = PENDING_OPEN.get(player.getUUID());
        if (left == null) {
            return;
        }
        if (left > 0) {
            PENDING_OPEN.put(player.getUUID(), left - 1);
            return;
        }
        PENDING_OPEN.remove(player.getUUID());
        if (isChoosing(player)) {
            syncState(player, true);
        }
    }

    /** 메뉴 열기 (명령어·단축키). 고를 수 없는 경우에도 구경은 할 수 있다. */
    public static void openMenu(ServerPlayer player) {
        openMenu(player, false);
    }

    /** browse: /eomclass 로 열 때. 직업을 구경만 하는 화면 (제목·선택 버튼 없음). */
    public static void openMenu(ServerPlayer player, boolean browse) {
        if (ClassRegistry.selectable().isEmpty()) {
            player.sendSystemMessage(Component.translatable("eomcraft_class.msg.no_classes").withStyle(ChatFormatting.RED));
            return;
        }
        syncState(player, true, browse);
    }

    // ------------------------------------------------------------------ 선택

    public static void handleChoose(ServerPlayer player, String classId, String ringId) {
        ClassDefinition def = ClassRegistry.get(classId);
        if (def == null || def.hidden) {
            player.sendSystemMessage(Component.translatable("eomcraft_class.msg.unknown", classId).withStyle(ChatFormatting.RED));
            syncState(player, false);
            return;
        }
        if (!canChoose(player)) {
            player.sendSystemMessage(Component.translatable("eomcraft_class.msg.no_reselect").withStyle(ChatFormatting.RED));
            syncState(player, false);
            return;
        }
        if (classId.equals(PlayerClassData.getClassId(player))) {
            syncState(player, false);
            return;
        }
        if (ringNext(player)) {
            RingOption option = RingOption.byId(ringId);
            if (option == null || !option.available()) {
                syncState(player, false);
                return;
            }
            // 직업보다 먼저 정해 두어야 setClass 가 반지 선택을 다시 요구하지 않는다.
            applyRing(player, option);
        }
        setClass(player, def, null);
    }

    /**
     * 직업을 바꾼다. giveKit 이 null 이면 설정(kitOnChange)대로, 아니면 그 값대로 장비를 준다.
     */
    public static void setClass(ServerPlayer player, ClassDefinition def, @Nullable Boolean giveKit) {
        boolean first = !PlayerClassData.hasClass(player);
        PlayerClassData.setClassId(player, def.id);
        PlayerClassData.setRemoved(player, false);
        PENDING_OPEN.remove(player.getUUID());
        applyAttributes(player, def);
        if (first) {
            player.setHealth(player.getMaxHealth());
        }

        boolean kit = giveKit != null ? giveKit : (!PlayerClassData.kitGiven(player) || ClassConfig.KIT_ON_CHANGE.get());
        if (kit) {
            giveKit(player, def);
            PlayerClassData.setKitGiven(player, true);
        }
        runCommands(player, def);
        if (PlayerClassData.getRing(player).isEmpty()) {
            PlayerClassData.setRingPending(player, true);
        }

        if (ClassConfig.ANNOUNCE_SELECTIONS.get()) {
            player.server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("eomcraft_class.msg.announce", player.getDisplayName(), def.name.copy().withStyle(ChatFormatting.GOLD)), false);
        } else {
            player.sendSystemMessage(Component.translatable("eomcraft_class.msg.chosen", def.name.copy().withStyle(ChatFormatting.GOLD)));
        }
        syncState(player, false);
    }

    public static void handleChooseRing(ServerPlayer player, String ringId) {
        RingOption option = RingOption.byId(ringId);
        if (option == null || !option.available() || !needsRing(player)) {
            syncState(player, false);
            return;
        }
        applyRing(player, option);
        syncState(player, false);
    }

    private static void applyRing(ServerPlayer player, RingOption option) {
        // /eomclass ring, choose 로 다시 고르는 경우: 전에 고른 반지를 뺀다.
        RingOption old = RingOption.byId(PlayerClassData.getRing(player));
        if (old != null && old != option && old.ring() != null) {
            CuriosCompat.removeEquipped(player, RingOption.SLOT, old.ring());
        }
        PlayerClassData.setRing(player, option.id);
        PlayerClassData.setRingPending(player, false);
        Item ring = option.ring();
        if (ring != null && !CuriosCompat.isEquipped(player, ring)) {
            equipRing(player, new ItemStack(ring));
        }
    }

    /** 빈 반지 슬롯에, 없으면 뺄 수 있는 반지와 바꿔서 장착한다. 그것도 안 되면 인벤토리에 준다. */
    private static void equipRing(ServerPlayer player, ItemStack ring) {
        if (CuriosCompat.equip(player, RingOption.SLOT, ring)) {
            return;
        }
        ItemStack displaced = CuriosCompat.swap(player, RingOption.SLOT, ring);
        if (displaced != null) {
            give(player, displaced);
            return;
        }
        EomClass.LOGGER.warn("[eomcraft_class] Could not equip {} on {}, giving it to the inventory", ring, player.getGameProfile().getName());
        player.sendSystemMessage(Component.translatable("eomcraft_class.msg.ring_not_equipped", ring.getHoverName()).withStyle(ChatFormatting.RED));
        give(player, ring);
    }

    /** 반지 선택 화면을 다시 띄운다 (OP 명령어). 직업이 없으면 직업을 고른 다음에 나온다. */
    public static void reopenRing(ServerPlayer player) {
        PlayerClassData.setRingPending(player, true);
        syncState(player, needsRing(player));
    }

    /** 직업만 지운다. 선택 화면은 띄우지 않고, 반지와 장비는 그대로 둔다. */
    public static void removeClass(ServerPlayer player) {
        PENDING_OPEN.remove(player.getUUID());
        PlayerClassData.setRemoved(player, true);
        dropClass(player);
    }

    /** 직업을 지우고 직업 → 반지 순서로 처음부터 다시 고르게 한다. */
    public static void rechoose(ServerPlayer player) {
        PlayerClassData.setRingPending(player, true);
        clearClass(player);
    }

    /** 직업을 지우고 바로 다시 고르게 한다. */
    public static void clearClass(ServerPlayer player) {
        PlayerClassData.setRemoved(player, false);
        dropClass(player);
        if (needsClass(player)) {
            PENDING_OPEN.put(player.getUUID(), 0);
        }
    }

    private static void dropClass(ServerPlayer player) {
        PlayerClassData.setClassId(player, "");
        removeAttributes(player);
        clampHealth(player);
        syncState(player, false);
    }

    // ------------------------------------------------------------------ 능력치

    public static void reapplyAttributes(ServerPlayer player) {
        ClassDefinition def = ClassRegistry.get(PlayerClassData.getClassId(player));
        if (def == null) {
            removeAttributes(player);
            clampHealth(player);
        } else {
            applyAttributes(player, def);
        }
    }

    public static void applyAttributes(ServerPlayer player, ClassDefinition def) {
        removeAttributes(player);
        for (int i = 0; i < def.attributes.size(); i++) {
            ClassDefinition.AttributeEntry e = def.attributes.get(i);
            Attribute attr = e.resolve();
            if (attr == null) {
                continue;
            }
            AttributeInstance inst = player.getAttribute(attr);
            if (inst == null) {
                EomClass.LOGGER.warn("[eomcraft_class] Player has no attribute {} (class {})", e.attribute(), def.id);
                continue;
            }
            UUID uuid = e.uuid(def.id, i);
            inst.removeModifier(uuid);
            inst.addPermanentModifier(new AttributeModifier(uuid, MODIFIER_NAME, e.value(), e.operation()));
        }
        clampHealth(player);
    }

    public static void removeAttributes(ServerPlayer player) {
        for (Attribute attr : ForgeRegistries.ATTRIBUTES.getValues()) {
            AttributeInstance inst = player.getAttribute(attr);
            if (inst == null) {
                continue;
            }
            List<UUID> remove = new ArrayList<>();
            for (AttributeModifier m : inst.getModifiers()) {
                if (MODIFIER_NAME.equals(m.getName())) {
                    remove.add(m.getId());
                }
            }
            remove.forEach(inst::removeModifier);
        }
    }

    private static void clampHealth(ServerPlayer player) {
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    // ------------------------------------------------------------------ 장비·명령

    public static void giveKit(ServerPlayer player, ClassDefinition def) {
        ItemStack main = def.mainHandStack();
        if (!main.isEmpty()) {
            if (player.getMainHandItem().isEmpty()) {
                player.setItemSlot(EquipmentSlot.MAINHAND, main);
            } else {
                give(player, main);
            }
        }
        ItemStack off = def.offHandStack();
        if (!off.isEmpty()) {
            if (player.getOffhandItem().isEmpty()) {
                player.setItemSlot(EquipmentSlot.OFFHAND, off);
            } else {
                give(player, off);
            }
        }
        for (ItemStack armor : def.armorStacks()) {
            EquipmentSlot slot = LivingEntity.getEquipmentSlotForItem(armor);
            if (slot.getType() == EquipmentSlot.Type.ARMOR && player.getItemBySlot(slot).isEmpty()) {
                player.setItemSlot(slot, armor);
            } else {
                give(player, armor);
            }
        }
        for (ClassDefinition.SlotEntry e : def.slots) {
            ItemStack stack = e.stack();
            if (!stack.isEmpty() && !CuriosCompat.equip(player, e.slot(), stack)) {
                EomClass.LOGGER.warn("[eomcraft_class] Could not equip {} in slot '{}' (class {}), giving it to the inventory", e.item(), e.slot(), def.id);
                give(player, stack);
            }
        }
        for (ItemStack item : def.itemStacks()) {
            give(player, item);
        }
        player.inventoryMenu.broadcastChanges();
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            player.drop(stack, false);
        }
    }

    private static void runCommands(ServerPlayer player, ClassDefinition def) {
        if (def.commands.isEmpty()) {
            return;
        }
        MinecraftServer server = player.server;
        var source = server.createCommandSourceStack()
                .withPermission(4)
                .withSuppressedOutput()
                .withLevel(player.serverLevel())
                .withPosition(player.position());
        for (String cmd : def.commands) {
            String c = cmd.replace("%player%", player.getGameProfile().getName()).replace("%uuid%", player.getStringUUID());
            if (c.startsWith("/")) {
                c = c.substring(1);
            }
            server.getCommands().performPrefixedCommand(source, c);
        }
    }

    // ------------------------------------------------------------------ 리로드

    /** 직업 파일을 다시 읽은 뒤: 모두에게 목록 전송, 능력치 다시 적용, OP 에게 문제 알림. */
    public static void afterReload(MinecraftServer server) {
        List<String> problems = ClassRegistry.problems();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            syncClasses(p);
            reapplyAttributes(p);
            syncState(p, false);
            if (needsClass(p) && !PENDING_OPEN.containsKey(p.getUUID())) {
                PENDING_OPEN.put(p.getUUID(), 0);
            }
            if (!problems.isEmpty() && p.hasPermissions(2)) {
                notifyProblems(p, problems);
            }
        }
    }

    public static void notifyProblems(ServerPlayer p, List<String> problems) {
        p.sendSystemMessage(Component.translatable("eomcraft_class.msg.problems", problems.size()).withStyle(ChatFormatting.GOLD));
        for (int i = 0; i < Math.min(5, problems.size()); i++) {
            p.sendSystemMessage(Component.literal(" - " + problems.get(i)).withStyle(ChatFormatting.GRAY));
        }
    }
}
