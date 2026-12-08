package io.qihai.content.admin;

import io.qihai.network.AdminPanelDarkRoomSyncS2CPayload;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理面板「小黑屋」成员：按在线玩家 UUID 追踪，同屋玩家共用独立语音频道，与屋外互不可闻。
 */
public final class DarkRoomTracker {

    public static final int MAX_MEMBERS = 128;
    private static final Map<UUID, String> MEMBERS_BY_UUID = new ConcurrentHashMap<>();

    private DarkRoomTracker() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(level -> clearAndSync(level.getServer()));
        OnGameEnd.EVENT.register((level, game) -> clearAndSync(level.getServer()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> clear());
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (remove(handler.player.getUUID())) {
                syncToAuthorized(server);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (MEMBERS_BY_UUID.isEmpty()) {
                return;
            }
            Component tip = Component.translatable("message.qihai.dark_room.in_room");
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (contains(player)) {
                    MEMBERS_BY_UUID.put(player.getUUID(), player.getGameProfile().getName());
                    player.displayClientMessage(tip, true);
                }
            }
        });
    }

    public static boolean contains(@Nullable UUID uuid) {
        return uuid != null && MEMBERS_BY_UUID.containsKey(uuid);
    }

    public static boolean contains(@Nullable Player player) {
        return player != null && contains(player.getUUID());
    }

    public static boolean contains(@Nullable String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        for (String existing : MEMBERS_BY_UUID.values()) {
            if (name.equalsIgnoreCase(existing)) {
                return true;
            }
        }
        return false;
    }

    public static boolean add(@Nullable MinecraftServer server, @Nullable String name) {
        if (server == null || name == null || name.isBlank()) {
            return false;
        }
        ServerPlayer target = server.getPlayerList().getPlayerByName(name);
        if (target == null) {
            return false;
        }
        return add(target);
    }

    public static boolean add(@Nullable ServerPlayer player) {
        if (player == null) {
            return false;
        }
        if (!MEMBERS_BY_UUID.containsKey(player.getUUID()) && MEMBERS_BY_UUID.size() >= MAX_MEMBERS) {
            return false;
        }
        return MEMBERS_BY_UUID.put(player.getUUID(), player.getGameProfile().getName()) == null;
    }

    public static boolean remove(@Nullable UUID uuid) {
        return uuid != null && MEMBERS_BY_UUID.remove(uuid) != null;
    }

    public static boolean remove(@Nullable MinecraftServer server, @Nullable String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        if (server != null) {
            ServerPlayer online = server.getPlayerList().getPlayerByName(name);
            if (online != null && remove(online.getUUID())) {
                return true;
            }
        }
        boolean removed = false;
        var it = MEMBERS_BY_UUID.entrySet().iterator();
        while (it.hasNext()) {
            if (name.equalsIgnoreCase(it.next().getValue())) {
                it.remove();
                removed = true;
            }
        }
        return removed;
    }

    public static void clear() {
        MEMBERS_BY_UUID.clear();
    }

    public static List<String> snapshot() {
        List<String> list = new ArrayList<>(MEMBERS_BY_UUID.values());
        Collections.sort(list, String.CASE_INSENSITIVE_ORDER);
        return list;
    }

    public static void clearAndSync(@Nullable MinecraftServer server) {
        clear();
        syncToAuthorized(server);
    }

    public static void syncToAuthorized(@Nullable MinecraftServer server) {
        if (server == null) {
            return;
        }
        List<String> names = snapshot();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (AdminPanelAccess.canUse(player)) {
                AdminPanelDarkRoomSyncS2CPayload.sendTo(player, names);
            }
        }
    }

    public static void syncTo(@Nullable ServerPlayer player) {
        if (player == null || !AdminPanelAccess.canUse(player)) {
            return;
        }
        AdminPanelDarkRoomSyncS2CPayload.sendTo(player, snapshot());
    }
}

