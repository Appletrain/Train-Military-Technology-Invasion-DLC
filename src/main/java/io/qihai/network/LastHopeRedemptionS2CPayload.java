package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 「救赎时刻」进度同步：{@code endGameTime == 0} 清除；否则为到期 {@code gameTime}。
 */
public record LastHopeRedemptionS2CPayload(long endGameTime) implements CustomPacketPayload {

    public static final Type<LastHopeRedemptionS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "last_hope_redemption"));
    public static final StreamCodec<FriendlyByteBuf, LastHopeRedemptionS2CPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_LONG, LastHopeRedemptionS2CPayload::endGameTime,
                    LastHopeRedemptionS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }
}
