package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** 请求刷新管理面板中选中训练人偶的物品栏。 */
public record AdminPanelDummyInfoRefreshC2SPayload(UUID dummyId) implements CustomPacketPayload {

    public static final Type<AdminPanelDummyInfoRefreshC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_info_refresh"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummyInfoRefreshC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> buf.writeUUID(payload.dummyId() == null
                            ? new UUID(0L, 0L) : payload.dummyId()),
                    buf -> new AdminPanelDummyInfoRefreshC2SPayload(buf.readUUID()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummyInfoRefreshC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummyInfoRefreshC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        if (!AdminPanelAccess.canUse(player)
                || !QihaiNetCodecs.allowRateLimited(player, "admin_dummy_info_refresh", 80L)) {
            return;
        }
        AdminPanelDummyInfoSyncS2CPayload.sendTo(player, payload.dummyId());
    }
}
