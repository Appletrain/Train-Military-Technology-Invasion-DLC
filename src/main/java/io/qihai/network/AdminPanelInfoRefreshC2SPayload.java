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

/** 请求刷新管理面板玩家信息。 */
public record AdminPanelInfoRefreshC2SPayload(String playerName) implements CustomPacketPayload {

    public static final Type<AdminPanelInfoRefreshC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_info_refresh"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelInfoRefreshC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> QihaiNetCodecs.writeUtfBounded(
                            buf, payload.playerName(), QihaiNetCodecs.MAX_NAME_LEN),
                    buf -> new AdminPanelInfoRefreshC2SPayload(buf.readUtf(QihaiNetCodecs.MAX_NAME_LEN)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelInfoRefreshC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelInfoRefreshC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        if (!AdminPanelAccess.canUse(player)
                || !QihaiNetCodecs.allowRateLimited(player, "admin_info_refresh", 80L)) {
            return;
        }
        AdminPanelInfoSyncS2CPayload.sendTo(player, payload.playerName());
    }
}
