package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuthSavedData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 同步管理面板授权：是否打开界面、自身是否授权/最高管理员、完整名单（仅授权者收到完整名单）。
 */
public record AdminPanelAuthSyncS2CPayload(
        boolean openScreen,
        boolean selfAuthorized,
        boolean selfSuperAdmin,
        boolean fullList,
        List<String> authorizedNames,
        List<String> superAdminNames
) implements CustomPacketPayload {

    public static final Type<AdminPanelAuthSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_auth_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelAuthSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeBoolean(payload.openScreen());
                        buf.writeBoolean(payload.selfAuthorized());
                        buf.writeBoolean(payload.selfSuperAdmin());
                        buf.writeBoolean(payload.fullList());
                        QihaiNetCodecs.writeBoundedList(
                                buf, payload.authorizedNames(), QihaiNetCodecs.MAX_PLAYER_LIST,
                                (b, name) -> QihaiNetCodecs.writeUtfBounded(b, name, QihaiNetCodecs.MAX_NAME_LEN));
                        QihaiNetCodecs.writeBoundedList(
                                buf, payload.superAdminNames(), QihaiNetCodecs.MAX_PLAYER_LIST,
                                (b, name) -> QihaiNetCodecs.writeUtfBounded(b, name, QihaiNetCodecs.MAX_NAME_LEN));
                    },
                    buf -> {
                        boolean open = buf.readBoolean();
                        boolean self = buf.readBoolean();
                        boolean superAdmin = buf.readBoolean();
                        boolean full = buf.readBoolean();
                        List<String> names = QihaiNetCodecs.readBoundedList(
                                buf, QihaiNetCodecs.MAX_PLAYER_LIST,
                                b -> b.readUtf(QihaiNetCodecs.MAX_NAME_LEN));
                        List<String> supers = QihaiNetCodecs.readBoundedList(
                                buf, QihaiNetCodecs.MAX_PLAYER_LIST,
                                b -> b.readUtf(QihaiNetCodecs.MAX_NAME_LEN));
                        return new AdminPanelAuthSyncS2CPayload(open, self, superAdmin, full, names, supers);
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
        boolean superAdmin = AdminPanelAccess.isSuperAdmin(player);
        boolean self = superAdmin || data.isAuthorized(player);
        boolean full = includeFullList && self;
        List<String> names = List.of();
        List<String> superNames = List.of();
        if (full) {
            Set<String> allAuth = new LinkedHashSet<>(data.authorizedNames());
            Set<String> supers = new LinkedHashSet<>();
            allAuth.add(AdminPanelAccess.FORCED_OWNER_NAME);
            supers.add(AdminPanelAccess.FORCED_OWNER_NAME);
            for (ServerPlayer online : player.server.getPlayerList().getPlayers()) {
                String n = online.getGameProfile().getName();
                if (AdminPanelAccess.isForcedOwner(online)) {
                    allAuth.add(n);
                    supers.add(n);
                    continue;
                }
                if (!data.isAuthorized(online)) {
                    continue;
                }
                allAuth.add(n);
                if (AdminPanelAccess.isVanillaSuperAdmin(online)) {
                    supers.add(n);
                }
            }
            names = new ArrayList<>(allAuth);
            superNames = new ArrayList<>(supers);
        }
        ServerPlayNetworking.send(player,
                new AdminPanelAuthSyncS2CPayload(openScreen, self, superAdmin, full, names, superNames));
    }

    /** 仅同步自身是否授权（不打开界面、不发完整名单）。 */
    public static void sendSelfOnly(ServerPlayer player, boolean selfAuthorized) {
        boolean superAdmin = AdminPanelAccess.isSuperAdmin(player);
        ServerPlayNetworking.send(player,
                new AdminPanelAuthSyncS2CPayload(
                        false, selfAuthorized || superAdmin, superAdmin, false, List.of(), List.of()));
    }

    public static void sendJoinSync(ServerPlayer player) {
        boolean self = AdminPanelAccess.canUse(player);
        sendSelfOnly(player, self);
    }
}

