package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.DarkRoomTracker;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * 客户端请求打开管理面板（手持物品；指令见 {@link AdminPanelCommandOpenC2SPayload}）；
 * 服务端严格按 {@link AdminPanelAccess#canUse} 鉴权后回传名单并打开界面。
 */
public record AdminPanelOpenC2SPayload() implements CustomPacketPayload {

    public static final Type<AdminPanelOpenC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_open"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelOpenC2SPayload> CODEC =
            StreamCodec.unit(new AdminPanelOpenC2SPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelOpenC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelOpenC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        if (!QihaiNetCodecs.allowRateLimited(player, "admin_open", 150L)) {
            return;
        }
        openIfAuthorized(player);
    }

    public static void openIfAuthorized(ServerPlayer player) {
        if (!AdminPanelAccess.canUse(player)) {
            AdminPanelAuthSyncS2CPayload.sendTo(player, false, false);
            player.displayClientMessage(
                    Component.translatable("screen.qihai.admin_panel.status.denied")
                            .withStyle(ChatFormatting.RED),
                    true);
            return;
        }
        AdminPanelAuthSyncS2CPayload.sendTo(player, true, true);
        AdminPanelRoleSyncS2CPayload.sendTo(player);
        AdminPanelPrebookSyncS2CPayload.sendTo(player);
        AdminPanelHistorySyncS2CPayload.sendTo(player);
        DarkRoomTracker.syncTo(player);
        AdminPanelAuditLog.log(player.server, player, "screen.qihai.admin_panel.audit.open");
        AdminPanelAuditLog.syncIfViewer(player);
    }
}

