package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 「最后的希望」登场字幕：客户端按亡命徒原版 Title 字号渲染。
 *
 * @param color ARGB/RGB 角色色；0 表示默认白
 */
public record LastHopeArriveS2CPayload(int color) implements CustomPacketPayload {

    public static final Type<LastHopeArriveS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "last_hope_arrive"));
    public static final StreamCodec<FriendlyByteBuf, LastHopeArriveS2CPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, LastHopeArriveS2CPayload::color,
                    LastHopeArriveS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }
}
