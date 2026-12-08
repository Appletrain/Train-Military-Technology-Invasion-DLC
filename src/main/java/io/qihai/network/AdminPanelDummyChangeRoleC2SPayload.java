package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.TrainingDummyTracker;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/** 给人偶改身份，不要求对局已开始。 */
public record AdminPanelDummyChangeRoleC2SPayload(UUID dummyId, String roleId) implements CustomPacketPayload {

    public static final Type<AdminPanelDummyChangeRoleC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_change_role"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummyChangeRoleC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUUID(payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId());
                        QihaiNetCodecs.writeUtfBounded(buf, payload.roleId(), QihaiNetCodecs.MAX_ID_LEN);
                    },
                    buf -> new AdminPanelDummyChangeRoleC2SPayload(
                            buf.readUUID(), buf.readUtf(QihaiNetCodecs.MAX_ID_LEN)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummyChangeRoleC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummyChangeRoleC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dummy_role", 80L)
                || payload.dummyId() == null || payload.roleId() == null
                || payload.roleId().isBlank()) {
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(actor.server, payload.dummyId());
        if (dummy == null) {
            AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
            return;
        }
        ResourceLocation roleLoc = ResourceLocation.tryParse(payload.roleId());
        SRERole newRole = roleLoc == null ? null : TMMRoles.ROLES.get(roleLoc);
        if (newRole == null) {
            return;
        }
        RoleUtils.changeRole(dummy, newRole, false, false, false);
        actor.sendSystemMessage(Component.translatable(
                "screen.qihai.admin_panel.roles.applied",
                dummy.getGameProfile().getName(),
                RoleUtils.getRoleName(newRole)));
        AdminPanelAuditLog.log(actor.server, actor,
                "screen.qihai.admin_panel.audit.change_role",
                dummy.getGameProfile().getName(),
                RoleUtils.getRoleName(newRole).getString());
        AdminPanelDummyInfoSyncS2CPayload.sendTo(actor, dummy.getUUID());
    }
}
