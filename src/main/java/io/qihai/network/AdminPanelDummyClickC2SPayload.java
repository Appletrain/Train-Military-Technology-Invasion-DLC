package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.TrainingDummyTracker;
import io.qihai.content.entity.TrainingDummyClickActions;
import io.qihai.content.entity.TrainingDummyFakePlayer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * 管理面板：假人左键/右键。
 * action：0=按一次，1=开始连点，2=停止连点。
 */
public record AdminPanelDummyClickC2SPayload(UUID dummyId, boolean right, byte action, int intervalSeconds)
        implements CustomPacketPayload {

    public static final byte ACTION_ONCE = 0;
    public static final byte ACTION_START = 1;
    public static final byte ACTION_STOP = 2;

    public static final Type<AdminPanelDummyClickC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dummy_click"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDummyClickC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeUUID(payload.dummyId() == null ? new UUID(0L, 0L) : payload.dummyId());
                        buf.writeBoolean(payload.right());
                        buf.writeByte(payload.action());
                        buf.writeVarInt(payload.intervalSeconds());
                    },
                    buf -> new AdminPanelDummyClickC2SPayload(
                            buf.readUUID(), buf.readBoolean(), buf.readByte(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDummyClickC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDummyClickC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dummy_click", 60L)
                || payload.dummyId() == null) {
            return;
        }
        ServerPlayer dummy = TrainingDummyTracker.find(actor.server, payload.dummyId());
        if (!(dummy instanceof TrainingDummyFakePlayer fake)) {
            AdminPanelDummyInfoSyncS2CPayload.sendEmpty(actor);
            return;
        }
        int interval = Mth.clamp(payload.intervalSeconds(), 1, 60);
        byte action = payload.action();
        boolean right = payload.right();
        String name = fake.getGameProfile().getName();
        if (action == ACTION_STOP) {
            if (right) {
                fake.stopRightClickRepeat();
            } else {
                fake.stopLeftClickRepeat();
            }
            AdminPanelAuditLog.log(actor.server, actor,
                    right
                            ? "screen.qihai.admin_panel.audit.dummy_click_right_stop"
                            : "screen.qihai.admin_panel.audit.dummy_click_left_stop",
                    name);
            return;
        }
        if (action == ACTION_START) {
            if (right) {
                fake.startRightClickRepeat(interval);
            } else {
                fake.startLeftClickRepeat(interval);
            }
            AdminPanelAuditLog.log(actor.server, actor,
                    right
                            ? "screen.qihai.admin_panel.audit.dummy_click_right_start"
                            : "screen.qihai.admin_panel.audit.dummy_click_left_start",
                    name, String.valueOf(interval));
            return;
        }
        if (right) {
            fake.stopRightClickRepeat();
            TrainingDummyClickActions.rightClick(fake);
        } else {
            fake.stopLeftClickRepeat();
            TrainingDummyClickActions.leftClick(fake);
        }
        AdminPanelAuditLog.log(actor.server, actor,
                right
                        ? "screen.qihai.admin_panel.audit.dummy_click_right_once"
                        : "screen.qihai.admin_panel.audit.dummy_click_left_once",
                name);
    }
}
