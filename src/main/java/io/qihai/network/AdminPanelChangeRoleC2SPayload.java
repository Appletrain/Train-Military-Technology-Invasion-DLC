package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelActionHistory;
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
 * 对局中更改目标玩家职业（需已授权）。
 */
public record AdminPanelChangeRoleC2SPayload(String playerName, String roleId) implements CustomPacketPayload {

    public static final Type<AdminPanelChangeRoleC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_change_role"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelChangeRoleC2SPayload> CODEC =
            StreamCodec.composite(
                    QihaiNetCodecs.NAME_UTF, AdminPanelChangeRoleC2SPayload::playerName,
                    QihaiNetCodecs.ID_UTF, AdminPanelChangeRoleC2SPayload::roleId,
                    AdminPanelChangeRoleC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelChangeRoleC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelChangeRoleC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_change_role", 80L)) {
            return;
        }
        AdminPanelActionHistory.applyChangeRole(actor, payload.playerName(), payload.roleId());
    }
}
