package io.qihai.client.admin;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 管理面板「局外预定身份」客户端缓存。
 */
public final class AdminPanelPrebookClient {

    private static final Map<String, ResourceLocation> BOOKINGS = new HashMap<>();
    private static final Map<String, ResourceLocation> MODIFIERS = new HashMap<>();
    private static boolean gameRunning;

    private AdminPanelPrebookClient() {
    }

    public static void clear() {
        BOOKINGS.clear();
        MODIFIERS.clear();
        gameRunning = false;
    }

    public static void applySync(boolean running, Map<String, ResourceLocation> bookings,
                                 Map<String, ResourceLocation> modifiers) {
        gameRunning = running;
        BOOKINGS.clear();
        MODIFIERS.clear();
        if (bookings != null) {
            BOOKINGS.putAll(bookings);
        }
        if (modifiers != null) {
            MODIFIERS.putAll(modifiers);
        }
    }

    public static boolean isGameRunning() {
        return gameRunning;
    }

    public static ResourceLocation getBookedRoleId(String playerName) {
        return BOOKINGS.get(playerName);
    }

    public static ResourceLocation getBookedModifierId(String playerName) {
        return MODIFIERS.get(playerName);
    }

    public static Map<String, ResourceLocation> bookings() {
        return Collections.unmodifiableMap(BOOKINGS);
    }

    /** 已预定该身份的玩家名；无人预定则为 null。 */
    @Nullable
    public static String findHolderOfRole(ResourceLocation roleId) {
        if (roleId == null) {
            return null;
        }
        for (Map.Entry<String, ResourceLocation> e : BOOKINGS.entrySet()) {
            if (roleId.equals(e.getValue())) {
                return e.getKey();
            }
        }
        return null;
    }

    /** 该身份是否已被其他玩家预定。 */
    public static boolean isRoleBookedByOther(String playerName, ResourceLocation roleId) {
        String holder = findHolderOfRole(roleId);
        return holder != null && (playerName == null || !holder.equals(playerName));
    }
}
