package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.role.falcon.FalconRemoteLinkTracker;
import io.qihai.role.falcon.FalconSquad;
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
 * 死亡玩家按 G 响应猎鹰远程链接。
 */
public record FalconRemoteLinkRespondC2SPayload() implements CustomPacketPayload {

    public static final Type<FalconRemoteLinkRespondC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "falcon_remote_link_respond"));
    public static final StreamCodec<FriendlyByteBuf, FalconRemoteLinkRespondC2SPayload> CODEC =
            StreamCodec.unit(new FalconRemoteLinkRespondC2SPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, FalconRemoteLinkRespondC2SPayload::receive);
    }

    private static void receive(@NotNull FalconRemoteLinkRespondC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer player = context.player();
        if (!QihaiNetCodecs.allowRateLimited(player, "falcon_remote_link", 150L)) {
            return;
        }
        // 未开放员工猎鹰链接时静默（场上无员工 / 未在召唤时旁观按 G 不应提示）
        if (!FalconRemoteLinkTracker.isAndersonEmployeeLinkOpen()) {
            return;
        }
        if (!FalconSquad.isEligibleDeadCandidate(player)) {
            player.displayClientMessage(
                    Component.translatable("message.qihai.anderson.summon.respond_not_eligible")
                            .withStyle(ChatFormatting.RED),
                    true);
            return;
        }
        if (FalconRemoteLinkTracker.hasResponded(player.getUUID())) {
            player.displayClientMessage(
                    Component.translatable("message.qihai.anderson.summon.respond_already")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return;
        }
        if (!FalconRemoteLinkTracker.tryRespond(player)) {
            return;
        }
        player.displayClientMessage(
                Component.translatable("message.qihai.anderson.summon.respond_ok")
                        .withStyle(ChatFormatting.GREEN),
                true);
    }
}
