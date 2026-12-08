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

/** 刷新局外预定同步。 */
public record AdminPanelPrebookRefreshC2SPayload() implements CustomPacketPayload {

    public static final Type<AdminPanelPrebookRefreshC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_prebook_refresh"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelPrebookRefreshC2SPayload> CODEC =
            StreamCodec.unit(new AdminPanelPrebookRefreshC2SPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelPrebookRefreshC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelPrebookRefreshC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        if (!AdminPanelAccess.canUse(player)
                || !QihaiNetCodecs.allowRateLimited(player, "admin_prebook_refresh", 80L)) {
            return;
        }
        AdminPanelPrebookSyncS2CPayload.sendTo(player);
    }
}
