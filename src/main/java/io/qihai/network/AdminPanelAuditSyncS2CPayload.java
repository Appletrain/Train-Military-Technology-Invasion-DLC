package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAuditLog;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** 同步管理面板审计日志（仅发送给所有者）。 */
public record AdminPanelAuditSyncS2CPayload(List<AdminPanelAuditLog.Entry> entries)
        implements CustomPacketPayload {

    public static final Type<AdminPanelAuditSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_audit_sync"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelAuditSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> QihaiNetCodecs.writeBoundedList(
                            buf, payload.entries(), AdminPanelAuditLog.MAX_ENTRIES,
                            (b, e) -> {
                                b.writeLong(e.timeMs());
                                QihaiNetCodecs.writeUtfBounded(b, e.actor(), QihaiNetCodecs.MAX_NAME_LEN);
                                QihaiNetCodecs.writeUtfBounded(b, e.actionKey(), QihaiNetCodecs.MAX_ID_LEN);
                                QihaiNetCodecs.writeBoundedList(
                                        b, e.args(), QihaiNetCodecs.MAX_AUDIT_ARGS,
                                        (ab, arg) -> QihaiNetCodecs.writeUtfBounded(ab, arg, QihaiNetCodecs.MAX_TEXT_LEN));
                            }),
                    buf -> new AdminPanelAuditSyncS2CPayload(
                            QihaiNetCodecs.readBoundedList(buf, AdminPanelAuditLog.MAX_ENTRIES, b -> {
                                long time = b.readLong();
                                String actor = b.readUtf(QihaiNetCodecs.MAX_NAME_LEN);
                                String key = b.readUtf(QihaiNetCodecs.MAX_ID_LEN);
                                List<String> args = QihaiNetCodecs.readBoundedList(
                                        b, QihaiNetCodecs.MAX_AUDIT_ARGS,
                                        ab -> ab.readUtf(QihaiNetCodecs.MAX_TEXT_LEN));
                                return new AdminPanelAuditLog.Entry(time, actor, key, args);
                            })));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static void sendTo(ServerPlayer viewer) {
        if (!AdminPanelAuditLog.canView(viewer)) {
            return;
        }
        ServerPlayNetworking.send(viewer, new AdminPanelAuditSyncS2CPayload(AdminPanelAuditLog.snapshot()));
    }
}
