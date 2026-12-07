package io.qihai.content.admin;

import io.qihai.network.AdminPanelDarkRoomSyncS2CPayload;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理面板「小黑屋」成员：同屋玩家共用独立语音频道，与屋外互不可闻。
 */
public final class DarkRoomTracker {

    private static final Set<String> MEMBERS = ConcurrentHashMap.newKeySet();

    private DarkRoomTracker() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(level -> clearAndSync(level.getServer()));
        OnGameEnd.EVENT.register((level, game) -> clearAndSync(level.getServer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (remove(handler.player.getGameProfile().getName())) {
                syncToAuthorized(server);
            }
        });
        // 物品栏上方持续提示
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (MEMBERS.isEmpty()) {
                return;
            }
            Component tip = Component.translatable("message.qihai.dark_room.in_room");
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (contains(player)) {
                    player.displayClientMessage(tip, true);
                }
            }
        });
    }

    public static boolean contains(@Nullable String name) {
        return name != null && !name.isBlank() && MEMBERS.contains(name);
    }

    public static boolean contains(@Nullable Player player) {
        return player != null && contains(player.getGameProfile().getName());
    }

    public static boolean add(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        return MEMBERS.add(name);
    }

    public static boolean remove(String name) {
        return name != null && MEMBERS.remove(name);
    }

    public static void clear() {
        MEMBERS.clear();
    }

    public static List<String> snapshot() {
        List<String> list = new ArrayList<>(MEMBERS);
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
