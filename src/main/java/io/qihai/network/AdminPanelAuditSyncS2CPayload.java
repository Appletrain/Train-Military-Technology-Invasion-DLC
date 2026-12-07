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
                    (buf, payload) -> {
                        List<AdminPanelAuditLog.Entry> list = payload.entries();
                        buf.writeVarInt(list.size());
                        for (AdminPanelAuditLog.Entry e : list) {
                            buf.writeLong(e.timeMs());
                            buf.writeUtf(e.actor());
                            buf.writeUtf(e.actionKey());
                            buf.writeVarInt(e.args().size());
                            for (String arg : e.args()) {
                                buf.writeUtf(arg == null ? "" : arg, 256);
                            }
                        }
                    },
                    buf -> {
                        int size = Math.min(buf.readVarInt(), AdminPanelAuditLog.MAX_ENTRIES);
                        List<AdminPanelAuditLog.Entry> list = new ArrayList<>(size);
                        for (int i = 0; i < size; i++) {
                            long time = buf.readLong();
                            String actor = buf.readUtf();
                            String key = buf.readUtf();
                            int argN = Math.min(buf.readVarInt(), 8);
                            List<String> args = new ArrayList<>(argN);
                            for (int j = 0; j < argN; j++) {
                                args.add(buf.readUtf(256));
                            }
                            list.add(new AdminPanelAuditLog.Entry(time, actor, key, args));
                        }
                        return new AdminPanelAuditSyncS2CPayload(list);
                    });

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
