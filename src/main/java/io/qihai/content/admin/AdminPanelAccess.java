package io.qihai.content.admin;

import net.minecraft.server.level.ServerPlayer;

/**
 * 管理面板操作权限：已授权即可，不要求手持管理面板（指令打开后也要能操作）。
 */
public final class AdminPanelAccess {

    private AdminPanelAccess() {
    }

    public static boolean canUse(ServerPlayer player) {
        if (player == null || player.server == null) {
            return false;
        }
        return AdminPanelAuthSavedData.get(player.server)
                .isAuthorized(player.getGameProfile().getName());
    }
}
