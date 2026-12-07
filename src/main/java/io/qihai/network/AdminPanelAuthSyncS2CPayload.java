package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAuthSavedData;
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
 * 同步管理面板授权：是否打开界面、自身是否授权、完整名单（仅授权者收到完整名单）。
 */
public record AdminPanelAuthSyncS2CPayload(
        boolean openScreen,
        boolean selfAuthorized,
        boolean fullList,
        List<String> authorizedNames
) implements CustomPacketPayload {

    public static final Type<AdminPanelAuthSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_auth_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelAuthSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeBoolean(payload.openScreen());
                        buf.writeBoolean(payload.selfAuthorized());
                        buf.writeBoolean(payload.fullList());
                        buf.writeVarInt(payload.authorizedNames().size());
                        for (String name : payload.authorizedNames()) {
                            buf.writeUtf(name);
                        }
                    },
                    buf -> {
                        boolean open = buf.readBoolean();
                        boolean self = buf.readBoolean();
                        boolean full = buf.readBoolean();
                        int size = buf.readVarInt();
                        List<String> names = new ArrayList<>(size);
                        for (int i = 0; i < size; i++) {
                            names.add(buf.readUtf());
                        }
                        return new AdminPanelAuthSyncS2CPayload(open, self, full, names);
                    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    /** 授权者：完整名单；可选打开界面。 */
    public static void sendTo(ServerPlayer player, boolean openScreen, boolean includeFullList) {
        AdminPanelAuthSavedData data = AdminPanelAuthSavedData.get(player.server);
        boolean self = data.isAuthorized(player.getGameProfile().getName());
        List<String> names = includeFullList && self
                ? new ArrayList<>(data.authorizedNames())
                : List.of();
        ServerPlayNetworking.send(player,
                new AdminPanelAuthSyncS2CPayload(openScreen, self, includeFullList && self, names));
    }

    /** 仅同步自身是否授权（不打开界面、不发完整名单）。 */
    public static void sendSelfOnly(ServerPlayer player, boolean selfAuthorized) {
        ServerPlayNetworking.send(player,
                new AdminPanelAuthSyncS2CPayload(false, selfAuthorized, false, List.of()));
    }

    public static void sendJoinSync(ServerPlayer player) {
        AdminPanelAuthSavedData data = AdminPanelAuthSavedData.get(player.server);
        boolean self = data.isAuthorized(player.getGameProfile().getName());
        sendSelfOnly(player, self);
    }
}
