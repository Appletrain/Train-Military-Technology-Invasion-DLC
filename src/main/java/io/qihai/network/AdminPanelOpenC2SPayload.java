package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.AdminPanelAuthSavedData;
import io.qihai.content.admin.DarkRoomTracker;
import io.qihai.register.QihaiItems;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 客户端请求打开管理面板；服务端校验授权后回传名单并打开界面。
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
        if (!holdingAdminPanel(player)) {
            return;
        }
        openIfAuthorized(player);
    }

    /** 已通过手持或指令密钥校验后，按授权名单打开管理面板。 */
    public static void openIfAuthorized(ServerPlayer player) {
        AdminPanelAuthSavedData data = AdminPanelAuthSavedData.get(player.server);
        if (!data.isAuthorized(player.getGameProfile().getName())) {
            AdminPanelAuthSyncS2CPayload.sendTo(player, false, false);
            return;
        }
        AdminPanelAuthSyncS2CPayload.sendTo(player, true, true);
        AdminPanelRoleSyncS2CPayload.sendTo(player);
        AdminPanelPrebookSyncS2CPayload.sendTo(player);
        AdminPanelHistorySyncS2CPayload.sendTo(player);
        DarkRoomTracker.syncTo(player);
        AdminPanelAuditLog.log(player.server, player, "screen.qihai.admin_panel.audit.open");
        // 所有者打开时额外确保拿到完整日志（log 已会广播，此处兜底）
        AdminPanelAuditLog.syncIfViewer(player);
    }

    private static boolean holdingAdminPanel(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        return main.is(QihaiItems.ADMIN_PANEL) || off.is(QihaiItems.ADMIN_PANEL);
    }
}
