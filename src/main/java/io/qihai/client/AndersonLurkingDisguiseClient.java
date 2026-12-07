package io.qihai.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端缓存：潜伏伪装机器人的伪装身份与是否已激活。
 */
@Environment(EnvType.CLIENT)
public final class AndersonLurkingDisguiseClient {

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private AndersonLurkingDisguiseClient() {
    }

    public static void apply(List<State> states) {
        STATES.clear();
        if (states == null) {
            return;
        }
        for (State state : states) {
            if (state != null && state.playerId() != null) {
                STATES.put(state.playerId(), state);
            }
        }
    }

    public static void clear() {
        STATES.clear();
    }

    public static State get(UUID playerId) {
        return playerId == null ? null : STATES.get(playerId);
    }

    /** 本地玩家是否为尚未激活的潜伏机器人（可看见激活信标）。 */
    public static boolean isLocalActivatable(UUID playerId) {
        State state = get(playerId);
        return state != null && !state.activated();
    }

    public record State(UUID playerId, ResourceLocation disguiseRoleId, boolean activated) {
    }
}
