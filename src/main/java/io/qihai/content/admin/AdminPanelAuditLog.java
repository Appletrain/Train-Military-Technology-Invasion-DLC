package io.qihai.content.admin;

import io.qihai.network.AdminPanelAuditSyncS2CPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 管理面板操作审计日志：仅所有者 {@link AdminPanelAuthSavedData#OWNER} 可查看。
 */
public final class AdminPanelAuditLog {

    public static final int MAX_ENTRIES = 120;

    public record Entry(long timeMs, String actor, String actionKey, List<String> args) {
        public Entry {
            actor = actor == null ? "" : actor;
            actionKey = actionKey == null ? "" : actionKey;
            args = args == null ? List.of() : List.copyOf(args);
        }
    }

    private static final List<Entry> ENTRIES = Collections.synchronizedList(new ArrayList<>());

    private AdminPanelAuditLog() {
    }

    public static boolean canView(@Nullable ServerPlayer player) {
        return player != null
                && AdminPanelAuthSavedData.OWNER.equals(player.getGameProfile().getName());
    }

    public static boolean canViewName(@Nullable String name) {
        return AdminPanelAuthSavedData.OWNER.equals(name);
    }

    public static List<Entry> snapshot() {
        synchronized (ENTRIES) {
            return List.copyOf(ENTRIES);
        }
    }

    public static void log(MinecraftServer server, ServerPlayer actor, String actionKey, String... args) {
        if (server == null || actor == null || actionKey == null || actionKey.isBlank()) {
            return;
        }
        Entry entry = new Entry(
                System.currentTimeMillis(),
                actor.getGameProfile().getName(),
                actionKey,
                args == null ? List.of() : List.of(args));
        synchronized (ENTRIES) {
            ENTRIES.add(entry);
            while (ENTRIES.size() > MAX_ENTRIES) {
                ENTRIES.removeFirst();
            }
        }
        syncToViewer(server);
    }

    public static void syncToViewer(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (canView(player)) {
                AdminPanelAuditSyncS2CPayload.sendTo(player);
            }
        }
    }

    public static void syncIfViewer(ServerPlayer player) {
        if (canView(player)) {
            AdminPanelAuditSyncS2CPayload.sendTo(player);
        }
    }
}
