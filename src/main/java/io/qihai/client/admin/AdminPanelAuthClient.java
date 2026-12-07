package io.qihai.client.admin;

import io.qihai.content.admin.AdminPanelAuthSavedData;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 客户端缓存的管理面板授权名单（由 S2C 同步）。
 */
public final class AdminPanelAuthClient {

    private static final Set<String> AUTHORIZED = new LinkedHashSet<>();
    private static boolean selfAuthorized;

    static {
        AUTHORIZED.add(AdminPanelAuthSavedData.OWNER);
    }

    private AdminPanelAuthClient() {
    }

    public static void clear() {
        AUTHORIZED.clear();
        AUTHORIZED.add(AdminPanelAuthSavedData.OWNER);
        selfAuthorized = false;
    }

    /**
     * @param fullList 为 true 时用 names 覆盖完整名单；为 false 时仅更新自身授权状态
     */
    public static void applySync(boolean selfAuth, boolean fullList, List<String> names) {
        selfAuthorized = selfAuth;
        if (!fullList) {
            return;
        }
        AUTHORIZED.clear();
        AUTHORIZED.add(AdminPanelAuthSavedData.OWNER);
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

    public static boolean isAuthorized(String playerName) {
        return AdminPanelAuthSavedData.OWNER.equals(playerName) || AUTHORIZED.contains(playerName);
    }

    public static Set<String> authorizedNames() {
        return Collections.unmodifiableSet(AUTHORIZED);
    }
}
