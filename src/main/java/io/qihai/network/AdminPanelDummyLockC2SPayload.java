package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.TrainingDummyTracker;
import io.qihai.content.entity.TrainingDummyFakePlayer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** 管理面板：锁定/解锁训练人偶（锁定后免疫 /tp、击退与击杀）。 */
public record AdminPanelDummyLockC2SPayload(UUID dummyId, boolean locked) implements CustomPacketPayload {

    public static final Type<AdminPanelDummyLockC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_lock"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummyLockC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUUID(payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId());
                        buf.writeBoolean(payload.locked());
                    },
                    buf -> new AdminPanelDummyLockC2SPayload(buf.readUUID(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummyLockC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummyLockC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dummy_lock", 80L)
                || payload.dummyId() == null) {
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(actor.server, payload.dummyId());
        if (!(dummy instanceof TrainingDummyFakePlayer fake)) {
            AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
            return;
        }
        fake.setTpLocked(payload.locked());
        AdminPanelAuditLog.log(actor.server, actor,
                payload.locked()
                        ? "screen.qihai.admin_panel.audit.dummy_lock"
                        : "screen.qihai.admin_panel.audit.dummy_unlock",
                fake.getGameProfile().getName());
        AdminPanelDummyInfoSyncS2CPayload.sendTo(actor, fake.getUUID());
    }
}
