package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 猎鹰「非生命扫描」高亮窗口同步：客户端用结束时间判定灰色高亮（0=清除）。
 */
public record FalconAndersonScanS2CPayload(long highlightEndGameTime) implements CustomPacketPayload {

    public static final Type<FalconAndersonScanS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "falcon_anderson_scan"));
    public static final StreamCodec<FriendlyByteBuf, FalconAndersonScanS2CPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, FalconAndersonScanS2CPayload::highlightEndGameTime,
                    FalconAndersonScanS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }
}
