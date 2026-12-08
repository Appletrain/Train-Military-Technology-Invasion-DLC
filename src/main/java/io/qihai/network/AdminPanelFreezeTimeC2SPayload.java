package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/** 管理面板暂停 / 恢复对局计时流逝。 */
public record AdminPanelFreezeTimeC2SPayload(boolean frozen) implements CustomPacketPayload {

    public static final Type<AdminPanelFreezeTimeC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_freeze_time"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelFreezeTimeC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> buf.writeBoolean(payload.frozen()),
                    buf -> new AdminPanelFreezeTimeC2SPayload(buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelFreezeTimeC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelFreezeTimeC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_freeze_time", 80L)) {
            return;
        }
        if (!GameUtils.isGameRunning(actor.level())) {
            return;
        }
        SREGameTimeComponent time = SREGameTimeComponent.KEY.get(actor.level());
        if (time == null) {
            return;
        }
        time.setTimeFrozen(payload.frozen());
        AdminPanelAuditLog.log(actor.server, actor,
                payload.frozen()
                        ? "screen.qihai.admin_panel.audit.time_pause"
                        : "screen.qihai.admin_panel.audit.time_resume");
    }
}
