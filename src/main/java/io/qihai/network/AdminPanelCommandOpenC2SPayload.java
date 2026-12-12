package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelCommandKey;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/**
 * 指令打开管理面板。服务端核对密钥后不要求手持管理面板。
 */
public record AdminPanelCommandOpenC2SPayload(String key) implements CustomPacketPayload {

    public static final Type<AdminPanelCommandOpenC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_command_open"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelCommandOpenC2SPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, AdminPanelCommandOpenC2SPayload::key,
                    AdminPanelCommandOpenC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelCommandOpenC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelCommandOpenC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        if (!AdminPanelCommandKey.matches(payload.key())) {
            return;
        }
        AdminPanelOpenC2SPayload.openIfAuthorized(context.player());
    }
}
