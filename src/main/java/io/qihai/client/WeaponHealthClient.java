package io.qihai.client;

import io.qihai.content.combat.WeaponHealth;
import net.minecraft.client.Minecraft;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端武器血条缓存（由 S2C 同步，本地按游戏时间推算回血）。
 */
public final class WeaponHealthClient {

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private record State(int baseHealth, long lastHurtGameTime) {
    }

    private WeaponHealthClient() {
    }

    public static void apply(UUID playerId, int baseHealth, long lastHurtGameTime) {
        if (baseHealth < 0) {
            STATES.remove(playerId);
            return;
        }
        STATES.put(playerId, new State(
                Math.min(WeaponHealth.MAX, Math.max(0, baseHealth)),
                lastHurtGameTime));
    }

    public static void clear() {
        STATES.clear();
    }

    /**
     * @return null 表示不显示血条（未受伤或已回满）
     */
    public static Integer getVisibleHealth(UUID playerId) {
        State state = STATES.get(playerId);
        if (state == null) {
            return null;
        }
        long gameTime = 0L;
        Minecraft client = Minecraft.getInstance();
        if (client.level != null) {
            gameTime = client.level.getGameTime();
        }
        int effective = WeaponHealth.getEffectiveHealth(
                state.baseHealth(), state.lastHurtGameTime(), gameTime);
        if (effective >= WeaponHealth.MAX) {
            return null;
        }
        return effective;
    }
}
