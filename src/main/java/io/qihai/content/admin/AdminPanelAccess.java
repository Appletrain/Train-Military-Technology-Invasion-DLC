package io.qihai.content.admin;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 管理面板操作权限：
 * <ul>
 *   <li>最高管理员（{@link #isSuperAdmin}）：原版 OP 等级 4 或单机/局域网房主，拥有面板全部权限、授权管理权与审计查看权</li>
 *   <li>授权协管（{@link #canUse}）：最高管理员或已被写入 {@link AdminPanelAuthSavedData} 的 UUID 玩家</li>
 * </ul>
 */
public final class AdminPanelAccess {

    private AdminPanelAccess() {
    }

    public static boolean isSuperAdmin(@Nullable ServerPlayer player) {
        if (player == null || player.server == null) {
            return false;
        }
        return player.hasPermissions(4)
                || player.server.isSingleplayerOwner(player.getGameProfile());
    }

    public static boolean canUse(@Nullable ServerPlayer player) {
        if (player == null || player.server == null) {
            return false;
        }
        return isSuperAdmin(player)
                || AdminPanelAuthSavedData.get(player.server).isAuthorized(player);
    }
}

