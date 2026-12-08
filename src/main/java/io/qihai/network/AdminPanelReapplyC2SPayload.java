package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelActionHistory;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/** 再次应用管理面板上一步操作。 */
public record AdminPanelReapplyC2SPayload() implements CustomPacketPayload {

    public static final Type<AdminPanelReapplyC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_reapply"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelReapplyC2SPayload> CODEC =
            StreamCodec.unit(new AdminPanelReapplyC2SPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelReapplyC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelReapplyC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!QihaiNetCodecs.allowRateLimited(actor, "admin_reapply", 80L)) {
            return;
        }
        AdminPanelActionHistory.reapply(actor);
    }
}
