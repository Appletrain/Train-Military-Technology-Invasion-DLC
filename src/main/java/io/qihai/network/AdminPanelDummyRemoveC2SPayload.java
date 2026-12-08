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

/** 管理面板：退出并移除训练人偶。 */
public record AdminPanelDummyRemoveC2SPayload(UUID dummyId) implements CustomPacketPayload {

    public static final Type<AdminPanelDummyRemoveC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_remove"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummyRemoveC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> buf.writeUUID(
                            payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId()),
                    buf -> new AdminPanelDummyRemoveC2SPayload(buf.readUUID()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummyRemoveC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummyRemoveC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dummy_remove", 100L)
                || payload.dummyId() == null) {
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(actor.server, payload.dummyId());
        if (!(dummy instanceof TrainingDummyFakePlayer fake)) {
            AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
            return;
        }
        String name = fake.getGameProfile().getName();
        AdminPanelAuditLog.log(actor.server, actor,
                "screen.qihai.admin_panel.audit.dummy_remove", name);
        fake.removeDummy();
        AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
    }
}
