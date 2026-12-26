package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 「最后的希望」死亡字幕：客户端按登场同款字号与角色色渲染。
 *
 * @param color ARGB/RGB 角色色；0 表示默认白
 */
public record LastHopeDiedS2CPayload(int color) implements CustomPacketPayload {

    public static final Type<LastHopeDiedS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "last_hope_died"));
    public static final StreamCodec<FriendlyByteBuf, LastHopeDiedS2CPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, LastHopeDiedS2CPayload::color,
                    LastHopeDiedS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }
}
