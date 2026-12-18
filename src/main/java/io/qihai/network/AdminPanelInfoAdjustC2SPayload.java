package io.qihai.network;

import io.wifi.starrailexpress.contract.economy.EconomyEvents.LedgerCategory;

import io.qihai.QihaiMod;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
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
 * 管理面板加减玩家金币或理智。
 * {@code coins=true} 时 {@code delta} 为金币增量；否则为理智增量（约 -1～1）。
 */
public record AdminPanelInfoAdjustC2SPayload(
        String playerName,
        boolean coins,
        float delta
) implements CustomPacketPayload {

    public static final Type<AdminPanelInfoAdjustC2SPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "admin_panel_info_adjust"));
    public static final StreamCodec<FriendlyByteBuf, AdminPanelInfoAdjustC2SPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        QihaiNetCodecs.writeUtfBounded(buf, payload.playerName(), QihaiNetCodecs.MAX_NAME_LEN);
                        buf.writeBoolean(payload.coins());
                        buf.writeFloat(payload.delta());
                    },
                    buf -> new AdminPanelInfoAdjustC2SPayload(
                            buf.readUtf(QihaiNetCodecs.MAX_NAME_LEN), buf.readBoolean(), buf.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, AdminPanelInfoAdjustC2SPayload::receive);
    }

    private static void receive(@NotNull AdminPanelInfoAdjustC2SPayload payload,
                                ServerPlayNetworking.@NotNull Context context) {
        ServerPlayer actor = context.player();
        if (!AdminPanelAccess.canUse(actor)
                || !Float.isFinite(payload.delta())
                || !QihaiNetCodecs.allowRateLimited(actor, "admin_info_adjust", 50L)) {
            return;
        }
        if (payload.playerName() == null || payload.playerName().isBlank()) {
            return;
        }
        ServerPlayer target = actor.server.getPlayerList().getPlayerByName(payload.playerName());
        if (target == null) {
            return;
        }

        if (payload.coins()) {
            int delta = Mth.clamp(Math.round(payload.delta()), -100000, 100000);
            if (delta == 0) {
                AdminPanelInfoSyncS2CPayload.sendTo(actor, payload.playerName());
                return;
            }
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(target);
            if (shop != null) {
                shop.award(delta, LedgerCategory.MODIFIER_EFFECT);
            }
            String sign = delta > 0 ? "+" + delta : String.valueOf(delta);
            AdminPanelAuditLog.log(actor.server, actor,
                    "screen.qihai.admin_panel.audit.coins",
                    payload.playerName(), sign);
        } else {
            float delta = Mth.clamp(payload.delta(), -1f, 1f);
            if (Math.abs(delta) < 0.0001f) {
                AdminPanelInfoSyncS2CPayload.sendTo(actor, payload.playerName());
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(target.level());
            SRERole role = game != null ? game.getRole(target) : null;
            if (role == null || role.getMoodType() != SRERole.MoodType.REAL) {
                AdminPanelInfoSyncS2CPayload.sendTo(actor, payload.playerName());
                return;
            }
            SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(target);
            if (mood != null) {
                mood.addMood(delta);
            }
            int pct = Math.round(delta * 100f);
            String sign = pct > 0 ? "+" + pct : String.valueOf(pct);
            AdminPanelAuditLog.log(actor.server, actor,
                    "screen.qihai.admin_panel.audit.sanity",
                    payload.playerName(), sign);
        }
        AdminPanelInfoSyncS2CPayload.sendTo(actor, payload.playerName());
    }
}
