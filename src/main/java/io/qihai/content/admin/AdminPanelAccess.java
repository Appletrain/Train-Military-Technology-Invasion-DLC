package io.qihai.content.admin;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 管理面板操作权限（白名单制）：
 * <ul>
 *   <li>{@link #canUse}：仅白名单内玩家，或强制所有者 {@link #FORCED_OWNER_NAME}</li>
 *   <li>{@link #isSuperAdmin}：强制所有者，或（白名单内且 OP4 / 房主）→ 可管理授权与审计</li>
 * </ul>
 */
public final class AdminPanelAccess {

    /** 始终拥有面板权限与授权管理权（不可从白名单移除）。 */
    public static final String FORCED_OWNER_NAME = "shiqihaiya";

    private AdminPanelAccess() {
    }

    public static boolean isForcedOwnerName(@Nullable String name) {
        return name != null && FORCED_OWNER_NAME.equalsIgnoreCase(name);
    }

    public static boolean isForcedOwner(@Nullable ServerPlayer player) {
        return player != null && isForcedOwnerName(player.getGameProfile().getName());
    }

    /** 原版意义上的高权限（不再单独授予面板使用权）。 */
    public static boolean isVanillaSuperAdmin(@Nullable ServerPlayer player) {
        if (player == null || player.server == null) {
            return false;
        }
        return player.hasPermissions(4)
                || player.server.isSingleplayerOwner(player.getGameProfile());
    }

    /**
     * 可管理授权名单与查看审计：强制所有者，或白名单内的 OP4 / 房主。
     */
    public static boolean isSuperAdmin(@Nullable ServerPlayer player) {
        if (isForcedOwner(player)) {
            return true;
        }
        return canUse(player) && isVanillaSuperAdmin(player);
    }

    /** 可使用管理面板：强制所有者，或白名单内玩家。 */
    public static boolean canUse(@Nullable ServerPlayer player) {
        if (player == null || player.server == null) {
            return false;
        }
        if (isForcedOwner(player)) {
            return true;
        }
        return AdminPanelAuthSavedData.get(player.server).isAuthorized(player);
    }
}
