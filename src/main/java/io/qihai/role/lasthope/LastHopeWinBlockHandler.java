package io.qihai.role.lasthope;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowGameEnd;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.game.GameUtils.WinStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.Nullable;

/**
 * 「最后的希望」存活时，阻止其他阵营/角色结算获胜；
 * 在「希望时刻」仅自己存活时结算独立胜利。
 */
public final class LastHopeWinBlockHandler {

    /** 允许 {@link io.wifi.starrailexpress.game.GameUtils#stopGame}（仅 last_hope 自身胜利路径）。 */
    private static final ThreadLocal<Boolean> ALLOW_STOP_GAME = ThreadLocal.withInitial(() -> false);

    private LastHopeWinBlockHandler() {
    }

    public static void register() {
        AllowGameEnd.EVENT.register(LastHopeWinBlockHandler::allowGameEnd);
    }

    public static void beginAllowStopGame() {
        ALLOW_STOP_GAME.set(true);
    }

    public static void endAllowStopGame() {
        ALLOW_STOP_GAME.remove();
    }

    public static boolean isStopGameAllowed() {
        return Boolean.TRUE.equals(ALLOW_STOP_GAME.get());
    }

    private static WinStatus allowGameEnd(ServerLevel serverLevel, WinStatus winStatus, boolean isLooseEnd) {
        // 希望时刻内杀光所有其他玩家 → 独立胜利
        if (tryClaimHopeMomentWin(serverLevel)) {
            return WinStatus.CUSTOM;
        }
        if (!shouldBlockGameEnd(serverLevel)) {
            return WinStatus.NOT_MODIFY;
        }
        // 当前本不应结束时不抢先改写
        if (winStatus == null || winStatus == WinStatus.NONE || winStatus == WinStatus.NOT_MODIFY) {
            return WinStatus.NOT_MODIFY;
        }
        return WinStatus.NONE;
    }

    /**
     * 希望时刻进行中且场上仅「最后的希望」存活时，结算独立胜利。
     *
     * @return 是否已触发胜利结算
     */
    public static boolean tryClaimHopeMomentWin(ServerLevel level) {
        if (level == null || !LastHopeRedemptionHandler.isActive()) {
            return false;
        }
        if (!GameUtils.isGameRunning(level)) {
            return false;
        }
        if (QihaiRoles.LAST_HOPE == null || QihaiRoles.LAST_HOPE_ID == null) {
            return false;
        }
        if (!isOnlyLastHopeAlive(level)) {
            return false;
        }
        RoleUtils.customWinnerWin(
                level,
                QihaiRoles.LAST_HOPE_ID.getPath(),
                QihaiRoles.LAST_HOPE.color());
        return true;
    }

    /** 场上存活玩家是否仅为「最后的希望」（至少一人）。 */
    public static boolean isOnlyLastHopeAlive(ServerLevel level) {
        if (level == null || QihaiRoles.LAST_HOPE == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return false;
        }
        boolean hasLastHope = false;
        for (ServerPlayer player : level.players()) {
            if (!GameUtils.isPlayerAliveAndSurvival(player)) {
                continue;
            }
            if (game.isRole(player, QihaiRoles.LAST_HOPE)) {
                hasLastHope = true;
            } else {
                return false;
            }
        }
        return hasLastHope;
    }

    /** 场上是否存在处于激活救赎期且存活的「最后的希望」。 */
    public static boolean shouldBlockGameEnd(ServerLevel level) {
        if (level == null || QihaiRoles.LAST_HOPE == null || !LastHopeRedemptionHandler.isActive()) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return false;
        }
        for (ServerPlayer player : level.players()) {
            if (GameUtils.isPlayerAliveAndSurvival(player)
                    && game.isRole(player, QihaiRoles.LAST_HOPE)
                    && LastHopeRedemptionHandler.isActive(player.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** 是否允许该自定义胜者 ID（仅 last_hope 自身可过）。 */
    public static boolean isAllowedCustomWinner(@Nullable String winnerId) {
        if (winnerId == null || QihaiRoles.LAST_HOPE_ID == null) {
            return false;
        }
        return QihaiRoles.LAST_HOPE_ID.getPath().equals(winnerId)
                || QihaiRoles.LAST_HOPE_ID.toString().equals(winnerId);
    }
}
