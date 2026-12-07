package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.AdminPanelAuthSavedData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * 切换某玩家是否可使用管理面板。
 */
public record AdminPanelAuthToggleC2SPayload(String playerName, boolean allow) implements CustomPacketPayload {

    public static final Type<AdminPanelAuthToggleC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_auth_toggle"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelAuthToggleC2SPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, AdminPanelAuthToggleC2SPayload::playerName,
                    ByteBufCodecs.BOOL, AdminPanelAuthToggleC2SPayload::allow,
                    AdminPanelAuthToggleC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelAuthToggleC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelAuthToggleC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        if (!AdminPanelAccess.canUse(player)) {
            return;
        }
        AdminPanelAuthSavedData data = AdminPanelAuthSavedData.get(player.server);
        data.setAuthorized(payload.playerName(), payload.allow());
        AdminPanelAuditLog.log(player.server, player,
                payload.allow()
                        ? "screen.qihai.admin_panel.audit.auth_allow"
                        : "screen.qihai.admin_panel.audit.auth_deny",
                payload.playerName());
        AdminPanelAuthSyncS2CPayload.sendTo(player, false, true);
        // 同步被改玩家的自身授权状态
        for (ServerPlayer online : player.server.getPlayerList().getPlayers()) {
            if (!online.getGameProfile().getName().equals(payload.playerName())) {
                continue;
            }
            boolean selfAuth = data.isAuthorized(online.getGameProfile().getName());
            if (online != player) {
                AdminPanelAuthSyncS2CPayload.sendSelfOnly(online, selfAuth);
            }
            break;
        }
    }
}
