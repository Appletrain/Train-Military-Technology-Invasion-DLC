package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.item.MechanicalRifleReloadHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * 机械步枪换弹请求（客户端 → 服务端）。须主手持枪。
 */
public record MechanicalRifleReloadPayload() implements CustomPacketPayload {

    public static final Type<MechanicalRifleReloadPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "mechanical_rifle_reload"));
    public static final StreamCodec<FriendlyByteBuf, MechanicalRifleReloadPayload> CODEC =
            StreamCodec.unit(new MechanicalRifleReloadPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, MechanicalRifleReloadPayload::receive);
    }

    private static void receive(@NotNull MechanicalRifleReloadPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        if (!QihaiNetCodecs.allowRateLimited(context.player(), "mech_rifle_reload", 150L)) {
            return;
        }
        MechanicalRifleReloadHandler.tryStart(context.player());
    }
}
