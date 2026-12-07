package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelActionHistory;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 同步管理面板撤销 / 再次应用按钮可用状态。
 */
public record AdminPanelHistorySyncS2CPayload(boolean canUndo, boolean canReapply)
        implements CustomPacketPayload {

    public static final Type<AdminPanelHistorySyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_history_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelHistorySyncS2CPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL, AdminPanelHistorySyncS2CPayload::canUndo,
                    ByteBufCodecs.BOOL, AdminPanelHistorySyncS2CPayload::canReapply,
                    AdminPanelHistorySyncS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void sendTo(ServerPlayer viewer) {
        ServerPlayNetworking.send(viewer, new AdminPanelHistorySyncS2CPayload(
                AdminPanelActionHistory.canUndo(viewer.getUUID()),
                AdminPanelActionHistory.canReapply(viewer.getUUID())));
    }
}
