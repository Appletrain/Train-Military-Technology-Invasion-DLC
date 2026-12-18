package io.qihai.network;

import io.qihai.QihaiMod;
import io.qihai.role.AndersonLurkingDisguiseTracker;
import io.qihai.role.AndersonSpectatorIdentityRestrict;
import io.wifi.starrailexpress.api.role.RoleRuntime;
import io.wifi.starrailexpress.event.OnDeathWithBody;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 按接收者权限同步潜伏伪装机器人的伪装身份与激活状态（供允许查看身份的旁观者/创造模式准星 HUD 使用）。
 * 存活参赛玩家及处于安德森旁观惩罚期的普通旁观者仅收到空列表（或已公开激活条目），杜绝抓包/ESP 透视未激活潜伏机器人身份。
 */
public record AndersonLurkingDisguiseSyncS2CPayload(List<Entry> entries) implements CustomPacketPayload {

    public static final Type<AndersonLurkingDisguiseSyncS2CPayload> ID =
            new Type<>(ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "lurking_disguise_sync"));
    public static final StreamCodec<FriendlyByteBuf, AndersonLurkingDisguiseSyncS2CPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> QihaiNetCodecs.writeBoundedList(
                            buf, payload.entries(), QihaiNetCodecs.MAX_PLAYER_LIST,
                            (b, entry) -> {
                                UUIDUtil.STREAM_CODEC.encode(b, entry.playerId());
                                b.writeBoolean(entry.disguiseRoleId() != null);
                                if (entry.disguiseRoleId() != null) {
                                    ResourceLocation.STREAM_CODEC.encode(b, entry.disguiseRoleId());
                                }
                                b.writeBoolean(entry.activated());
                            }),
                    buf -> new AndersonLurkingDisguiseSyncS2CPayload(
                            QihaiNetCodecs.readBoundedList(buf, QihaiNetCodecs.MAX_PLAYER_LIST, b -> {
                                UUID id = UUIDUtil.STREAM_CODEC.decode(b);
                                ResourceLocation disguise = b.readBoolean()
                                        ? ResourceLocation.STREAM_CODEC.decode(b)
                                        : null;
                                boolean activated = b.readBoolean();
                                return new Entry(id, disguise, activated);
                            })));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
        OnGameStarted.EVENT.register(level -> syncAll());
        OnDeathWithBody.EVENT.register((victim, killer, deathReason, body) -> {
            if (victim instanceof ServerPlayer sp && sp.getServer() != null) {
                sp.getServer().execute(() -> sendTo(sp));
            }
        });
        OnPlayerDeath.EVENT.register((player, deathReason) -> {
            if (player instanceof ServerPlayer sp && sp.getServer() != null) {
                sp.getServer().execute(() -> sendTo(sp));
            }
        });
    }

    public static void syncAll() {
        MinecraftServer server = RoleRuntime.server();
        if (server == null) {
            return;
        }
        List<Entry> full = snapshotEntries(true);
        List<Entry> activatedOnly = snapshotEntries(false);
        for (ServerPlayer player : PlayerLookup.all(server)) {
            sendScoped(player, full, activatedOnly);
        }
    }

    public static void sendTo(ServerPlayer player) {
        if (player == null) {
            return;
        }
        sendScoped(player, snapshotEntries(true), snapshotEntries(false));
    }

    private static void sendScoped(ServerPlayer viewer, List<Entry> full, List<Entry> activatedOnly) {
        if (canViewUnactivatedIdentity(viewer)) {
            ServerPlayNetworking.send(viewer, new AndersonLurkingDisguiseSyncS2CPayload(full));
        } else if (GameUtils.isPlayerSpectator(viewer) || viewer.isCreative()) {
            ServerPlayNetworking.send(viewer, new AndersonLurkingDisguiseSyncS2CPayload(activatedOnly));
        } else {
            ServerPlayNetworking.send(viewer, new AndersonLurkingDisguiseSyncS2CPayload(List.of()));
        }
    }

    private static boolean canViewUnactivatedIdentity(ServerPlayer viewer) {
        if (viewer == null) {
            return false;
        }
        if (viewer.isCreative()) {
            return true;
        }
        if (!GameUtils.isPlayerSpectator(viewer)) {
            return false;
        }
        if (viewer.hasPermissions(2)) {
            return true;
        }
        return !AndersonSpectatorIdentityRestrict.shouldSustainPenalty(viewer.level());
    }

    private static List<Entry> snapshotEntries(boolean includeUnactivated) {
        List<Entry> entries = new ArrayList<>();
        for (AndersonLurkingDisguiseTracker.Snapshot snapshot : AndersonLurkingDisguiseTracker.snapshots()) {
            if (!includeUnactivated && !snapshot.activated()) {
                continue;
            }
            entries.add(new Entry(snapshot.playerId(), snapshot.disguiseRoleId(), snapshot.activated()));
        }
        return entries;
    }

    public record Entry(UUID playerId, ResourceLocation disguiseRoleId, boolean activated) {
    }
}

