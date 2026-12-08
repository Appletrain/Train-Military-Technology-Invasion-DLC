package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.DarkRoomTracker;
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
 * 将玩家加入 / 移出小黑屋。
 */
public record AdminPanelDarkRoomToggleC2SPayload(String playerName, boolean add) implements CustomPacketPayload {

    public static final Type<AdminPanelDarkRoomToggleC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_dark_room_toggle"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelDarkRoomToggleC2SPayload> CODEC =
            StreamCodec.composite(
                    QihaiNetCodecs.NAME_UTF, AdminPanelDarkRoomToggleC2SPayload::playerName,
                    ByteBufCodecs.BOOL, AdminPanelDarkRoomToggleC2SPayload::add,
                    AdminPanelDarkRoomToggleC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelDarkRoomToggleC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelDarkRoomToggleC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_dark_room", 80L)) {
            return;
        }
        String name = payload.playerName();
        if (name == null || name.isBlank()) {
            return;
        }
        boolean changed = payload.add()
                ? DarkRoomTracker.add(actor.server, name)
                : DarkRoomTracker.remove(actor.server, name);
        if (!changed) {
            DarkRoomTracker.syncTo(actor);
            return;
        }
        AdminPanelAuditLog.log(actor.server, actor,
                payload.add()
                        ? "screen.qihai.admin_panel.audit.dark_room_add"
                        : "screen.qihai.admin_panel.audit.dark_room_remove",
                name);
        DarkRoomTracker.syncToAuthorized(actor.server);
    }
}
