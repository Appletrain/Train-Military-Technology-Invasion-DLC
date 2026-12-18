package io.qihai.client.admin;

import io.qihai.content.admin.AdminPanelAccess;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 客户端缓存的管理面板授权名单（由服务端 S2C 同步）。
 * 强制所有者 {@link AdminPanelAccess#FORCED_OWNER_NAME} 本地始终视为已授权。
 */
public final class AdminPanelAuthClient {

    private static final Set<String> AUTHORIZED = new LinkedHashSet<>();
    private static final Set<String> SUPER_ADMINS = new LinkedHashSet<>();
    private static boolean selfAuthorized;
    private static boolean selfSuperAdmin;

    private AdminPanelAuthClient() {
    }

    public static void clear() {
        AUTHORIZED.clear();
        SUPER_ADMINS.clear();
        selfAuthorized = false;
        selfSuperAdmin = false;
    }

    public static void applySync(
            boolean selfAuth,
            boolean selfSuper,
            boolean fullList,
            List<String> names,
            List<String> superAdminNames) {
        selfAuthorized = selfAuth || selfSuper;
        selfSuperAdmin = selfSuper;
        if (!fullList) {
            return;
        }
        AUTHORIZED.clear();
        SUPER_ADMINS.clear();
        if (superAdminNames != null) {
            for (String name : superAdminNames) {
                if (name != null && !name.isBlank()) {
                    SUPER_ADMINS.add(name);
                    AUTHORIZED.add(name);
                }
            }
        }
        if (names != null) {
            for (String name : names) {
                if (name != null && !name.isBlank()) {
                    AUTHORIZED.add(name);
                }
            }
        }
    }

    public static boolean isSelfAuthorized() {
        return selfAuthorized;
    }

    public static boolean isSelfSuperAdmin() {
        return selfSuperAdmin;
    }

    public static boolean isSuperAdmin(String playerName) {
        return AdminPanelAccess.isForcedOwnerName(playerName)
                || (playerName != null && SUPER_ADMINS.contains(playerName));
    }

    public static boolean isAuthorized(String playerName) {
        return AdminPanelAccess.isForcedOwnerName(playerName)
                || (playerName != null && (SUPER_ADMINS.contains(playerName) || AUTHORIZED.contains(playerName)));
    }

    public static Set<String> authorizedNames() {
        return Collections.unmodifiableSet(AUTHORIZED);
    }
}

