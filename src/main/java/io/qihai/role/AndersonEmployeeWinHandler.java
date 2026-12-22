package io.qihai.role;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowGameEnd;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.game.GameUtils.WinStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.role.ModRoles;
import org.agmas.noellesroles.role.touhou.RedHouseRoles;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.UUID;

/**
 * 安德森员工结算（获胜优先级低于芙兰朵露、小透明等可存活获胜角色）：
 * <ul>
 *   <li>场上有存活安德森时，杀手方或好人方任意一方全体阵亡（KILLERS / PASSENGERS）不结束游戏</li>
 *   <li>仅自己存活 → 独立胜利</li>
 *   <li>时间结束仍存活，且场上没有更高优先级的存活获胜角色 → 独立胜利</li>
 *   <li>员工改职后若仍为独立中立胜口径，由 {@link AndersonFactionFollow} 让单位共享同一获胜条件</li>
 * </ul>
 */
public final class AndersonEmployeeWinHandler {

    private AndersonEmployeeWinHandler() {
    }

    public static void register() {
        AllowGameEnd.EVENT.register(AndersonEmployeeWinHandler::allowGameEnd);
    }

    private static WinStatus allowGameEnd(ServerLevel serverLevel, WinStatus winStatus, boolean isLooseEnd) {
        if (isLooseEnd) {
            return WinStatus.NOT_MODIFY;
        }

        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverLevel);
        ServerPlayer anderson = findAliveAnderson(serverLevel, game);
        if (anderson != null) {
            return resolveIndependentAndersonWin(serverLevel, game, winStatus, true);
        }

        // 员工已改职：阵营已跟随标准阵营时走引擎胜负；独立中立胜则延续同一口径
        if (AndersonFactionFollow.isIndependentWinFollow()
                && (AndersonFactionFollow.findLeader(serverLevel) != null
                || AndersonFactionFollow.hasAliveAndersonUnit(serverLevel, game))) {
            return resolveIndependentAndersonWin(serverLevel, game, winStatus, false);
        }

        return WinStatus.NOT_MODIFY;
    }

    private static WinStatus resolveIndependentAndersonWin(
            ServerLevel serverLevel,
            SREGameWorldComponent game,
            WinStatus winStatus,
            boolean asAndersonEmployee
    ) {
        int aliveCount = countAlive(serverLevel);

        // 仅自己 / 仅安德森侧存活：独立胜利
        if (aliveCount <= 1 || onlyAndersonSideAlive(serverLevel, game, asAndersonEmployee)) {
            return claimWin(serverLevel, asAndersonEmployee);
        }

        // 时间结束：若存在小透明 / 芙兰朵露 / 其他好人等可存活获胜者，则让位
        if (winStatus == WinStatus.TIME) {
            if (hasHigherPrioritySurviveWinner(serverLevel, game)) {
                return WinStatus.NOT_MODIFY;
            }
            return claimWin(serverLevel, asAndersonEmployee);
        }

        // 场上存在安德森侧：杀手方 / 好人方任一阵营团灭时不结束
        if (winStatus == WinStatus.KILLERS || winStatus == WinStatus.PASSENGERS) {
            return WinStatus.NONE;
        }

        return WinStatus.NOT_MODIFY;
    }

    private static boolean onlyAndersonSideAlive(
            ServerLevel serverLevel,
            SREGameWorldComponent game,
            boolean asAndersonEmployee
    ) {
        for (ServerPlayer player : serverLevel.players()) {
            if (!PlayerParticipation.isActive(player)) {
                continue;
            }
            if (asAndersonEmployee) {
                if (!game.isRole(player, QihaiRoles.ANDERSON_EMPLOYEE)
                        && !AndersonFactionFollow.isAndersonUnitPlayer(game, player)) {
                    return false;
                }
            } else {
                UUID leader = AndersonFactionFollow.leaderId();
                boolean isLeader = leader != null && leader.equals(player.getUUID());
                if (!isLeader && !AndersonFactionFollow.isAndersonUnitPlayer(game, player)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static WinStatus claimWin(ServerLevel serverLevel, boolean asAndersonEmployee) {
        if (asAndersonEmployee || AndersonFactionFollow.leaderRole() == null) {
            RoleUtils.customWinnerWin(
                    serverLevel,
                    QihaiRoles.ANDERSON_EMPLOYEE_ID.getPath(),
                    QihaiRoles.ANDERSON_EMPLOYEE.color());
        } else {
            SRERole leaderRole = AndersonFactionFollow.leaderRole();
            RoleUtils.customWinnerWin(
                    serverLevel,
                    leaderRole.identifier().getPath(),
                    leaderRole.color());
        }
        return WinStatus.CUSTOM;
    }

    /**
     * 比安德森更高优先级的「可存活获胜」角色是否仍存活。
     * <p>
     * 含：芙兰朵露（独立存活胜）、小透明及所有好人阵营（时间结束走乘客胜）、年兽等。
     * {@link org.agmas.noellesroles.CustomWinnerClass} 会优先处理芙兰/自定义存活胜；
     * 此处主要避免安德森在时间结束时抢走小透明等好人的 TIME 结算。
     */
    private static boolean hasHigherPrioritySurviveWinner(ServerLevel serverLevel, SREGameWorldComponent game) {
        for (ServerPlayer player : serverLevel.players()) {
            if (!PlayerParticipation.isActive(player)) {
                continue;
            }
            SRERole role = game.getRole(player);
            if (role == null || role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID)) {
                continue;
            }
            // 跟随中的领袖与安德森单位不视为「更高优先级」竞争者
            if (AndersonFactionFollow.isActive()) {
                UUID leader = AndersonFactionFollow.leaderId();
                if ((leader != null && leader.equals(player.getUUID()))
                        || AndersonFactionFollow.isAndersonUnitPlayer(game, player)) {
                    continue;
                }
            }

            // 芙兰朵露
            if (game.isRole(player, RedHouseRoles.FURANDORU)
                    || "furandoru".equals(role.identifier().getPath())) {
                return true;
            }

            // 小透明
            if (game.isRole(player, ModRoles.GHOST)
                    || "ghost".equals(role.identifier().getPath())) {
                return true;
            }

            // 其他好人（乘客 / 警长）：时间结束优先乘客胜
            if (role.isInnocent() && !role.isNeutrals()) {
                return true;
            }

            // 年兽等其他存活向独立胜
            if ("nianshou".equals(role.identifier().getPath())) {
                return true;
            }
        }
        return false;
    }

    private static ServerPlayer findAliveAnderson(ServerLevel serverLevel, SREGameWorldComponent game) {
        for (ServerPlayer player : serverLevel.players()) {
            if (PlayerParticipation.isActive(player)
                    && game.isRole(player, QihaiRoles.ANDERSON_EMPLOYEE)) {
                return player;
            }
        }
        return null;
    }

    private static int countAlive(ServerLevel serverLevel) {
        int count = 0;
        for (ServerPlayer player : serverLevel.players()) {
            if (PlayerParticipation.isActive(player)) {
                count++;
            }
        }
        return count;
    }
}
