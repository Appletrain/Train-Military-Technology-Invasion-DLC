package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 「救赎时刻」进度同步：{@code endGameTime == 0} 清除；否则为到期 {@code gameTime}。
 * <p>
 * 附带希望玩家 UUID：客户端角色表受可见性过滤，旁观者/其他人往往拿不到
 * {@code last_hope}，必须用此 UUID 才能套用特殊皮并避免被 Steve/Alex 覆盖。
 */
public record LastHopeRedemptionS2CPayload(long endGameTime, @Nullable UUID hopePlayerId)
        implements CustomPacketPayload {

    public static final Type<LastHopeRedemptionS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "last_hope_redemption"));
    public static final StreamCodec<FriendlyByteBuf, LastHopeRedemptionS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeVarLong(payload.endGameTime());
                        buf.writeBoolean(payload.hopePlayerId() != null);
                        if (payload.hopePlayerId() != null) {
                            buf.writeUUID(payload.hopePlayerId());
                        }
                    },
                    buf -> {
                        long end = buf.readVarLong();
                        UUID hope = buf.readBoolean() ? buf.readUUID() : null;
                        return new LastHopeRedemptionS2CPayload(end, hope);
                    });

    /** 清除包。 */
    public static LastHopeRedemptionS2CPayload clear() {
        return new LastHopeRedemptionS2CPayload(0L, null);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }
}
