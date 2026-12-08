package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

/**
 * 管理面板加减对局剩余时间。{@code deltaSeconds} 仅允许 ±1 / ±5 / ±10 / ±100。
 */
public record AdminPanelAdjustTimeC2SPayload(int deltaSeconds) implements CustomPacketPayload {

    private static final int[] ALLOWED = {1, 5, 10, 100};

    public static final Type<AdminPanelAdjustTimeC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_adjust_time"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelAdjustTimeC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> buf.writeVarInt(payload.deltaSeconds()),
                    buf -> new AdminPanelAdjustTimeC2SPayload(buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelAdjustTimeC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelAdjustTimeC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_adjust_time", 60L)) {
            return;
        }
        if (!isAllowed(payload.deltaSeconds())) {
            return;
        }
        if (!GameUtils.isGameRunning(actor.level())) {
            return;
        }
        SREGameTimeComponent time = SREGameTimeComponent.KEY.get(actor.level());
        if (time == null) {
            return;
        }
        int ticks = GameConstants.getInTicks(0, Math.abs(payload.deltaSeconds()));
        int next = payload.deltaSeconds() > 0
                ? time.getTime() + ticks
                : time.getTime() - ticks;
        time.setTime(Mth.clamp(next, 0, Integer.MAX_VALUE / 4));
        String sign = payload.deltaSeconds() > 0
                ? "+" + payload.deltaSeconds()
                : String.valueOf(payload.deltaSeconds());
        AdminPanelAuditLog.log(actor.server, actor,
                "screen.qihai.admin_panel.audit.time", sign);
    }

    private static boolean isAllowed(int seconds) {
        int abs = Math.abs(seconds);
        for (int allowed : ALLOWED) {
            if (abs == allowed) {
                return true;
            }
        }
        return false;
    }
}
