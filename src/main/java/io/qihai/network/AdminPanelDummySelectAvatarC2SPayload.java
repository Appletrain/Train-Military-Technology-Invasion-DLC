package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.DummyShopAvatarSelect;
import io.qihai.content.admin.TrainingDummyTracker;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** 管理面板：让训练人偶在商店头像技能中选定一名玩家。 */
public record AdminPanelDummySelectAvatarC2SPayload(UUID dummyId, UUID targetId) implements CustomPacketPayload {

    public static final Type<AdminPanelDummySelectAvatarC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_select_avatar"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummySelectAvatarC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUUID(payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId());
                        buf.writeUUID(payload.targetId() == null ? new UUID(0L, 0L) : payload.targetId());
                    },
                    buf -> new AdminPanelDummySelectAvatarC2SPayload(buf.readUUID(), buf.readUUID()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummySelectAvatarC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummySelectAvatarC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dummy_avatar", 80L)
                || payload.dummyId() == null || payload.targetId() == null) {
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(actor.server, payload.dummyId());
        if (dummy == null) {
            AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
            return;
        }
        ServerPlayer target = actor.server.getPlayerList().getPlayer(payload.targetId());
        String targetName = target != null ? target.getGameProfile().getName() : payload.targetId().toString();
        boolean used = DummyShopAvatarSelect.select(dummy, payload.targetId());
        actor.sendSystemMessage(Component.translatable(
                used
                        ? "screen.qihai.admin_panel.training_dummy.avatar.ok"
                        : "screen.qihai.admin_panel.training_dummy.avatar.fail",
                dummy.getGameProfile().getName(), targetName));
        if (used) {
            AdminPanelAuditLog.log(actor.server, actor,
                    "screen.qihai.admin_panel.audit.dummy_select_avatar",
                    dummy.getGameProfile().getName(), targetName);
        }
        AdminPanelDummyInfoSyncS2CPayload.sendTo(actor, dummy.getUUID());
    }
}
