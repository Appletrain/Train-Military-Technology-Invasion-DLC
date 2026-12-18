package io.qihai.content.admin;

import io.qihai.content.entity.TrainingDummyFakePlayer;
import io.qihai.content.entity.TrainingDummySkin;
import io.qihai.network.AdminPanelDummySyncS2CPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** 服务端当前训练人偶名单，供管理面板同步。 */
public final class TrainingDummyTracker {

    public record DummyEntry(UUID id, String name) {
    }

    private static final Map<UUID, String> NAMES = new ConcurrentHashMap<>();
    /** 生成序号（对局内递增；清空全部人偶时归零）。 */
    private static final AtomicInteger SPAWN_SEQ = new AtomicInteger(0);

    private TrainingDummyTracker() {
    }

    /** 下一只人偶将使用的展示名（尚未占用序号）。 */
    public static String peekNextSpawnName() {
        return TrainingDummySkin.DEFAULT_NAME + (SPAWN_SEQ.get() + 1);
    }

    /** 成功生成后占用序号并返回展示名：{@code training dummy} + 序号。 */
    public static String commitSpawnName() {
        return TrainingDummySkin.DEFAULT_NAME + SPAWN_SEQ.incrementAndGet();
    }

    public static void put(UUID id, String name) {
        if (id == null || name == null || name.isBlank()) {
            return;
        }
        NAMES.put(id, name);
    }

    public static void remove(UUID id) {
        if (id != null) {
            NAMES.remove(id);
        }
    }

    public static int count() {
        return NAMES.size();
    }

    public static boolean hasName(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        for (String existing : NAMES.values()) {
            if (candidate.equalsIgnoreCase(existing)) {
                return true;
            }
        }
        return false;
    }

    public static void clear() {
        NAMES.clear();
        SPAWN_SEQ.set(0);
    }

    public static void clearAndRemoveAll(@Nullable MinecraftServer server) {
        if (server != null) {
            for (UUID id : new ArrayList<>(NAMES.keySet())) {
                ServerPlayer player = find(server, id);
                if (player instanceof TrainingDummyFakePlayer dummy) {
                    dummy.removeDummy();
                }
            }
        }
        clear();
    }

    public static List<DummyEntry> entries() {
        List<DummyEntry> list = new ArrayList<>(NAMES.size());
        NAMES.forEach((id, name) -> list.add(new DummyEntry(id, name)));
        return list;
    }

    public static ServerPlayer find(MinecraftServer server, UUID id) {
        if (server == null || id == null) {
            return null;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player instanceof TrainingDummyFakePlayer) {
            return player;
        }
        return null;
    }

    public static void syncTo(ServerPlayer player) {
        if (player != null && AdminPanelAccess.canUse(player)) {
            AdminPanelDummySyncS2CPayload.sendTo(player, entries());
        }
    }

    public static void syncAuthorized(MinecraftServer server) {
        if (server == null) {
            return;
        }
        List<DummyEntry> list = entries();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (AdminPanelAccess.canUse(player)) {
                AdminPanelDummySyncS2CPayload.sendTo(player, list);
            }
        }
    }
}
