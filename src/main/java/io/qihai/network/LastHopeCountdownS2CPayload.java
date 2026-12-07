package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 「最后的希望？」死亡倒计时同步。
 * {@code endGameTime == 0} 表示清除；否则为世界 {@code gameTime} 到期时刻。
 */
public record LastHopeCountdownS2CPayload(long endGameTime) implements CustomPacketPayload {

    public static final Type<LastHopeCountdownS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "last_hope_countdown"));
    public static final StreamCodec<FriendlyByteBuf, LastHopeCountdownS2CPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_LONG, LastHopeCountdownS2CPayload::endGameTime,
                    LastHopeCountdownS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }
}
