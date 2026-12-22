package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.role.AndersonFactionFollow;
import io.wifi.starrailexpress.api.role.RoleRuntime;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 同步安德森单位职业模板的阵营跟随状态到客户端（改写本地 {@code SRERole} 标志）。
 */
public record AndersonFactionFollowS2CPayload(
        boolean active,
        boolean innocent,
        boolean canUseKiller,
        boolean neutrals,
        boolean vigilanteTeam,
        boolean neutralForKiller,
        boolean neutralForInnocent,
        boolean canSeeTeammateKiller
) implements CustomPacketPayload {

    public static final Type<AndersonFactionFollowS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "anderson_faction_follow"));
    public static final StreamCodec<FriendlyByteBuf, AndersonFactionFollowS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeBoolean(payload.active());
                        buf.writeBoolean(payload.innocent());
                        buf.writeBoolean(payload.canUseKiller());
                        buf.writeBoolean(payload.neutrals());
                        buf.writeBoolean(payload.vigilanteTeam());
                        buf.writeBoolean(payload.neutralForKiller());
                        buf.writeBoolean(payload.neutralForInnocent());
                        buf.writeBoolean(payload.canSeeTeammateKiller());
                    },
                    buf -> new AndersonFactionFollowS2CPayload(
                            buf.readBoolean(),
                            buf.readBoolean(),
                            buf.readBoolean(),
                            buf.readBoolean(),
                            buf.readBoolean(),
                            buf.readBoolean(),
                            buf.readBoolean(),
                            buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    public static AndersonFactionFollowS2CPayload currentPayload() {
        AndersonFactionFollow.FactionSnapshot snap = AndersonFactionFollow.current();
        if (!AndersonFactionFollow.isActive() || snap == null) {
            return new AndersonFactionFollowS2CPayload(
                    false, false, false, false, false, false, false, false);
        }
        return new AndersonFactionFollowS2CPayload(
                true,
                snap.innocent(),
                snap.canUseKiller(),
                snap.neutrals(),
                snap.vigilanteTeam(),
                snap.neutralForKiller(),
                snap.neutralForInnocent(),
                snap.canSeeTeammateKiller());
    }

    public static void syncAll() {
        MinecraftServer server = RoleRuntime.server();
        if (server == null) {
            return;
        }
        AndersonFactionFollowS2CPayload payload = currentPayload();
        for (ServerPlayer player : PlayerLookup.all(server)) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    public static void sendTo(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ServerPlayNetworking.send(player, currentPayload());
    }

    /** 客户端应用：还原或写入单位职业阵营。 */
    public void applyClient() {
        AndersonFactionFollow.captureDefaultsIfNeeded();
        if (!active) {
            AndersonFactionFollow.restoreDefaults();
            return;
        }
        AndersonFactionFollow.FactionSnapshot snap = new AndersonFactionFollow.FactionSnapshot(
                innocent,
                canUseKiller,
                neutrals,
                vigilanteTeam,
                neutralForKiller,
                neutralForInnocent,
                canSeeTeammateKiller);
        for (var role : AndersonFactionFollow.unitRoles()) {
            if (role != null) {
                AndersonFactionFollow.applyTo(role, snap);
            }
        }
    }
}
