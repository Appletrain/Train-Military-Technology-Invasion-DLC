package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 侦查「高效骇入」同步：全客户端更新透视结束时间（0=清除）。
 */
public record FalconHackVisionS2CPayload(long endGameTime) implements CustomPacketPayload {

    public static final Type<FalconHackVisionS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "falcon_hack_vision"));
    public static final StreamCodec<FriendlyByteBuf, FalconHackVisionS2CPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_LONG, FalconHackVisionS2CPayload::endGameTime,
                    FalconHackVisionS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }
}
