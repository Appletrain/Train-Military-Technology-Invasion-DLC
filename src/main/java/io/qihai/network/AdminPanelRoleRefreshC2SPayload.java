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

/** 刷新管理面板职业同步数据。 */
public record AdminPanelRoleRefreshC2SPayload() implements CustomPacketPayload {

    public static final Type<AdminPanelRoleRefreshC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_role_refresh"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelRoleRefreshC2SPayload> CODEC =
            StreamCodec.unit(new AdminPanelRoleRefreshC2SPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelRoleRefreshC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelRoleRefreshC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        if (!AdminPanelAccess.canUse(player)
                || !QihaiNetCodecs.allowRateLimited(player, "admin_role_refresh", 80L)) {
            return;
        }
        AdminPanelRoleSyncS2CPayload.sendTo(player);
    }
}
