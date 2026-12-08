package io.qihai.content.item;

import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * QH2 型：无射击冷却，但长按右键不可连发——须松开后再按才能再射。
 * 服务端：本 tick 有射击包则保持封锁；整 tick 无射击包则解除，允许下一次点击。
 */
public final class SemiAutoPistolQh2FireGate {

    private static final Set<UUID> NEEDS_RELEASE = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> SHOT_THIS_TICK = ConcurrentHashMap.newKeySet();

    private SemiAutoPistolQh2FireGate() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(level -> clear());
        OnGameEnd.EVENT.register((level, game) -> clear());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            NEEDS_RELEASE.removeIf(id -> !SHOT_THIS_TICK.contains(id));
            SHOT_THIS_TICK.clear();
        });
    }

    public static void clearAll() {
        clear();
    }

    private static void clear() {
        NEEDS_RELEASE.clear();
        SHOT_THIS_TICK.clear();
    }

    /** @return true 若允许本次射击 */
    public static boolean tryBeginShot(ServerPlayer player) {
        UUID id = player.getUUID();
        if (NEEDS_RELEASE.contains(id)) {
            SHOT_THIS_TICK.add(id);
            return false;
        }
        NEEDS_RELEASE.add(id);
        SHOT_THIS_TICK.add(id);
        return true;
    }
}
