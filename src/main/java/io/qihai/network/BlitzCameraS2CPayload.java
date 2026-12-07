package io.qihai.network;

import io.qihai.QihaiMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 剑载核心视角：{@code true} 第三人称背后；{@code false} 第一人称。
 */
public record BlitzCameraS2CPayload(boolean thirdPerson) implements CustomPacketPayload {

    public static final Type<BlitzCameraS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "blitz_camera"));
    public static final StreamCodec<FriendlyByteBuf, BlitzCameraS2CPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, BlitzCameraS2CPayload::thirdPerson,
                    BlitzCameraS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void send(ServerPlayer player, boolean thirdPerson) {
        ServerPlayNetworking.send(player, new BlitzCameraS2CPayload(thirdPerson));
    }
}
