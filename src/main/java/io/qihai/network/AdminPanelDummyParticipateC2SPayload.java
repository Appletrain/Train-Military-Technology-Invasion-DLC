package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.TrainingDummyTracker;
import io.wifi.starrailexpress.cca.ParticipationComponent;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** 管理面板：设置训练人偶是否参与对局。 */
public record AdminPanelDummyParticipateC2SPayload(UUID dummyId, boolean participating)
        implements CustomPacketPayload {

    public static final Type<AdminPanelDummyParticipateC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_participate"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummyParticipateC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUUID(payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId());
                        buf.writeBoolean(payload.participating());
                    },
                    buf -> new AdminPanelDummyParticipateC2SPayload(buf.readUUID(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummyParticipateC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummyParticipateC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dummy_part", 80L)
                || payload.dummyId() == null) {
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(actor.server, payload.dummyId());
        if (dummy == null) {
            AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
            return;
        }
        ParticipationComponent.KEY.get(dummy.level()).setParticipating(dummy.getUUID(), payload.participating());
        AdminPanelAuditLog.log(actor.server, actor,
                payload.participating()
                        ? "screen.qihai.admin_panel.audit.dummy_participate_on"
                        : "screen.qihai.admin_panel.audit.dummy_participate_off",
                dummy.getGameProfile().getName());
        AdminPanelDummyInfoSyncS2CPayload.sendTo(actor, dummy.getUUID());
    }
}
