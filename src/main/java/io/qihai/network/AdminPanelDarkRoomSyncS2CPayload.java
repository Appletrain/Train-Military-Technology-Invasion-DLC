package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 同步小黑屋成员名单（仅授权管理员接收）。
 */
public record AdminPanelDarkRoomSyncS2CPayload(List<String> memberNames) implements CustomPacketPayload {

    public static final Type<AdminPanelDarkRoomSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dark_room_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDarkRoomSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeVarInt(payload.memberNames().size());
                        for (String name : payload.memberNames()) {
                            buf.writeUtf(name);
                        }
                    },
                    buf -> {
                        int size = buf.readVarInt();
                        List<String> names = new ArrayList<>(size);
                        for (int i = 0; i < size; i++) {
                            names.add(buf.readUtf());
                        }
                        return new AdminPanelDarkRoomSyncS2CPayload(names);
                    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void sendTo(ServerPlayer player, List<String> names) {
        ServerPlayNetworking.send(player,
                new AdminPanelDarkRoomSyncS2CPayload(names == null ? List.of() : List.copyOf(names)));
    }
}
