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
 * 对局中为目标玩家添加修饰符。
 */
public record AdminPanelGiveModifierC2SPayload(String playerName, String modifierId)
        implements CustomPacketPayload {

    public static final Type<AdminPanelGiveModifierC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_give_modifier"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelGiveModifierC2SPayload> CODEC =
            StreamCodec.composite(
                    QihaiNetCodecs.NAME_UTF, AdminPanelGiveModifierC2SPayload::playerName,
                    QihaiNetCodecs.ID_UTF, AdminPanelGiveModifierC2SPayload::modifierId,
                    AdminPanelGiveModifierC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelGiveModifierC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelGiveModifierC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_give_mod", 80L)) {
            return;
        }
        AdminPanelActionHistory.applyGiveModifier(actor, payload.playerName(), payload.modifierId());
    }
}
