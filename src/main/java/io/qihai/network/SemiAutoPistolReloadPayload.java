package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.item.SemiAutoPistolReloadHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * 半自动手枪开始更换弹药（按 R；需持续 5 秒，切换物品会中断）。
 */
public record SemiAutoPistolReloadPayload() implements CustomPacketPayload {

    public static final Type<SemiAutoPistolReloadPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "semi_auto_pistol_reload"));
    public static final StreamCodec<FriendlyByteBuf, SemiAutoPistolReloadPayload> CODEC =
            StreamCodec.unit(new SemiAutoPistolReloadPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, SemiAutoPistolReloadPayload::receive);
    }

    private static void receive(@NotNull SemiAutoPistolReloadPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        if (!QihaiNetCodecs.allowRateLimited(context.player(), "pistol_reload", 150L)) {
            return;
        }
        SemiAutoPistolReloadHandler.tryStart(context.player());
    }
}
