package com.eomcraft.eomclass.network;

import com.eomcraft.eomclass.EomClass;
import com.eomcraft.eomclass.client.ClientClassState;
import com.eomcraft.eomclass.server.ClassManager;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    private Network() {
    }

    private static final String VERSION = "4";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(EomClass.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        int i = 0;
        CHANNEL.messageBuilder(SyncClasses.class, i++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncClasses::encode).decoder(SyncClasses::decode).consumerMainThread(SyncClasses::handle).add();
        CHANNEL.messageBuilder(State.class, i++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(State::encode).decoder(State::decode).consumerMainThread(State::handle).add();
        CHANNEL.messageBuilder(Choose.class, i++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Choose::encode).decoder(Choose::decode).consumerMainThread(Choose::handle).add();
        CHANNEL.messageBuilder(OpenMenu.class, i++, NetworkDirection.PLAY_TO_SERVER)
                .encoder((p, b) -> {
                }).decoder(b -> new OpenMenu()).consumerMainThread(OpenMenu::handle).add();
        CHANNEL.messageBuilder(ChooseRing.class, i++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ChooseRing::encode).decoder(ChooseRing::decode).consumerMainThread(ChooseRing::handle).add();
    }

    public static void toPlayer(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void toServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }

    /** 서버 → 클라: 직업 목록 (id → JSON). */
    public record SyncClasses(Map<String, String> classes) {
        static void encode(SyncClasses p, FriendlyByteBuf buf) {
            buf.writeVarInt(p.classes.size());
            p.classes.forEach((id, json) -> {
                buf.writeUtf(id);
                buf.writeUtf(json, 262144);
            });
        }

        static SyncClasses decode(FriendlyByteBuf buf) {
            int n = buf.readVarInt();
            Map<String, String> map = new LinkedHashMap<>();
            for (int k = 0; k < n; k++) {
                map.put(buf.readUtf(), buf.readUtf(262144));
            }
            return new SyncClasses(map);
        }

        static void handle(SyncClasses p, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientClassState.onSyncClasses(p.classes));
            ctx.get().setPacketHandled(true);
        }
    }

    /**
     * 서버 → 클라: 내 직업 상태.
     * mustChoose: 직업이 없어 반드시 골라야 함 (메뉴를 닫을 수 없음).
     * open: 지금 메뉴를 연다. canChoose: 선택 버튼을 쓸 수 있음.
     * mustChooseRing: 직업은 정해졌고 반지만 골라야 함. ringNext: 직업을 고르면 반지도 이어서 골라야 함.
     * browse: /eomclass 로 열린 구경용 화면 (제목·선택 버튼 없음).
     */
    public record State(String current, boolean mustChoose, boolean open, boolean canChoose, boolean mustChooseRing,
                        boolean ringNext, boolean browse) {
        static void encode(State p, FriendlyByteBuf buf) {
            buf.writeUtf(p.current);
            buf.writeBoolean(p.mustChoose);
            buf.writeBoolean(p.open);
            buf.writeBoolean(p.canChoose);
            buf.writeBoolean(p.mustChooseRing);
            buf.writeBoolean(p.ringNext);
            buf.writeBoolean(p.browse);
        }

        static State decode(FriendlyByteBuf buf) {
            return new State(buf.readUtf(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                    buf.readBoolean(), buf.readBoolean());
        }

        static void handle(State p, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientClassState.onState(p));
            ctx.get().setPacketHandled(true);
        }
    }

    /** 클라 → 서버: 이 직업과 반지를 고른다. 반지를 고를 필요가 없으면 ringId 는 빈 문자열. */
    public record Choose(String classId, String ringId) {
        static void encode(Choose p, FriendlyByteBuf buf) {
            buf.writeUtf(p.classId);
            buf.writeUtf(p.ringId);
        }

        static Choose decode(FriendlyByteBuf buf) {
            return new Choose(buf.readUtf(), buf.readUtf());
        }

        static void handle(Choose p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                ClassManager.handleChoose(player, p.classId, p.ringId);
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** 클라 → 서버: 직업은 그대로 두고 이 반지를 고른다 (RingOption 의 id). */
    public record ChooseRing(String ringId) {
        static void encode(ChooseRing p, FriendlyByteBuf buf) {
            buf.writeUtf(p.ringId);
        }

        static ChooseRing decode(FriendlyByteBuf buf) {
            return new ChooseRing(buf.readUtf());
        }

        static void handle(ChooseRing p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                ClassManager.handleChooseRing(player, p.ringId);
            }
            ctx.get().setPacketHandled(true);
        }
    }

    /** 클라 → 서버: 메뉴 열기 요청 (단축키). */
    public record OpenMenu() {
        static void handle(OpenMenu p, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) {
                ClassManager.openMenu(player);
            }
            ctx.get().setPacketHandled(true);
        }
    }
}
