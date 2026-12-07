package io.qihai.client.admin;

import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 管理面板「更改身份」客户端缓存：对局状态与玩家当前职业。
 */
public final class AdminPanelRoleClient {

    private static final Map<String, ResourceLocation> PLAYER_ROLES = new HashMap<>();
    private static boolean gameRunning;

    private AdminPanelRoleClient() {
    }

    public static void clear() {
        PLAYER_ROLES.clear();
        gameRunning = false;
    }

    public static void applySync(boolean running, Map<String, ResourceLocation> roles) {
        gameRunning = running;
        PLAYER_ROLES.clear();
        if (roles != null) {
            PLAYER_ROLES.putAll(roles);
        }
    }

    public static boolean isGameRunning() {
        return gameRunning;
    }

    public static ResourceLocation getRoleId(String playerName) {
        return PLAYER_ROLES.get(playerName);
    }

    public static Map<String, ResourceLocation> playerRoles() {
        return Collections.unmodifiableMap(PLAYER_ROLES);
    }
}
