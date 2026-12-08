package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelActionHistory;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * 局外预定 / 清除预定身份或修饰符。对局进行中拒绝。
 * {@code roleId} 为空字符串表示清除。{@code modifier} 为 true 时操作修饰符。
 */
public record AdminPanelPrebookSetC2SPayload(String playerName, String roleId, boolean modifier)
        implements CustomPacketPayload {

    public static final Type<AdminPanelPrebookSetC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_prebook_set"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelPrebookSetC2SPayload> CODEC =
            StreamCodec.composite(
                    QihaiNetCodecs.NAME_UTF, AdminPanelPrebookSetC2SPayload::playerName,
                    QihaiNetCodecs.ID_UTF, AdminPanelPrebookSetC2SPayload::roleId,
                    ByteBufCodecs.BOOL, AdminPanelPrebookSetC2SPayload::modifier,
                    AdminPanelPrebookSetC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelPrebookSetC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelPrebookSetC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_prebook_set", 80L)) {
            return;
        }
        if (payload.playerName() == null || payload.playerName().isBlank()) {
            return;
        }
        io.qihai.content.admin.AdminPanelPrebookSavedData.get(actor.server)
                .bindIdentity(actor.server, payload.playerName());
        boolean clear = payload.roleId() == null || payload.roleId().isBlank();
        if (clear) {
            AdminPanelActionHistory.applyPrebookClear(actor, payload.playerName(), payload.modifier());
        } else {
            AdminPanelActionHistory.applyPrebookSet(
                    actor, payload.playerName(), payload.roleId(), payload.modifier());
        }
    }
}
