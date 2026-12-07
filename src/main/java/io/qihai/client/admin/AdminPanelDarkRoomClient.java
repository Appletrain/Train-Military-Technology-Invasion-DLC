package io.qihai.client.admin;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 客户端缓存的小黑屋成员名单。
 */
public final class AdminPanelDarkRoomClient {

    private static final Set<String> MEMBERS = new LinkedHashSet<>();

    private AdminPanelDarkRoomClient() {
    }

    public static void clear() {
        MEMBERS.clear();
    }

    public static void applySync(List<String> names) {
        MEMBERS.clear();
        if (names == null) {
            return;
        }
        for (String name : names) {
            if (name != null && !name.isBlank()) {
                MEMBERS.add(name);
            }
        }
    }

    public static boolean contains(String playerName) {
        return playerName != null && MEMBERS.contains(playerName);
    }

    public static Set<String> members() {
        return Collections.unmodifiableSet(MEMBERS);
    }
}
