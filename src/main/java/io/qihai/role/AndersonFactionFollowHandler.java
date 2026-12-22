package io.qihai.role;

import io.qihai.QihaiMod;
import io.qihai.network.AndersonFactionFollowS2CPayload;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.agmas.harpymodloader.events.ModdedRoleRemoved;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 监听安德森员工改职：将其新阵营同步到其他安德森单位职业模板。
 */
public final class AndersonFactionFollowHandler {

    /** 刚卸下安德森员工、等待赋新职的玩家。 */
    private static final Set<UUID> PENDING_LEADERS = new HashSet<>();

    private AndersonFactionFollowHandler() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(level -> {
            AndersonFactionFollow.captureDefaultsIfNeeded();
            AndersonFactionFollow.clearAndRestore();
            AndersonFactionFollowS2CPayload.syncAll();
        });
        OnGameEnd.EVENT.register((level, game) -> {
            PENDING_LEADERS.clear();
            AndersonFactionFollow.clearAndRestore();
            AndersonFactionFollowS2CPayload.syncAll();
        });
        ModdedRoleRemoved.EVENT.register(AndersonFactionFollowHandler::onRoleRemoved);
        ModdedRoleAssigned.EVENT.register(AndersonFactionFollowHandler::onRoleAssigned);
    }

    private static void onRoleRemoved(Player player, SRERole oldRole) {
        if (!(player instanceof ServerPlayer sp) || oldRole == null) {
            return;
        }
        if (oldRole.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID)) {
            PENDING_LEADERS.add(sp.getUUID());
        }
    }

    private static void onRoleAssigned(ServerPlayer player, SRERole role) {
        if (player == null || role == null) {
            return;
        }
        UUID id = player.getUUID();
        if (!PENDING_LEADERS.remove(id)) {
            // 已在跟随中的领袖再次改职：继续跟随新阵营
            if (AndersonFactionFollow.isActive()
                    && id.equals(AndersonFactionFollow.leaderId())
                    && !role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID)) {
                applyFollow(player, role);
            }
            return;
        }
        if (role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID)) {
            AndersonFactionFollow.clearAndRestore();
            AndersonFactionFollowS2CPayload.syncAll();
            return;
        }
        applyFollow(player, role);
    }

    private static void applyFollow(ServerPlayer leader, SRERole newRole) {
        AndersonFactionFollow.followLeader(leader, newRole);
        AndersonFactionFollowS2CPayload.syncAll();
        notifyUnits(leader.serverLevel(), newRole);
        QihaiMod.LOGGER.info(
                "Anderson faction follow: leader={} -> {} (independentWin={})",
                leader.getScoreboardName(),
                newRole.identifier(),
                AndersonFactionFollow.isIndependentWinFollow());
    }

    private static void notifyUnits(ServerLevel level, SRERole newRole) {
        if (level == null || newRole == null) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        Component msg = Component.translatable(
                        "message.qihai.anderson.faction_follow",
                        newRole.getName())
                .withStyle(ChatFormatting.AQUA);
        for (ServerPlayer player : level.players()) {
            if (!PlayerParticipation.isActive(player)) {
                continue;
            }
            if (AndersonFactionFollow.isAndersonUnitPlayer(game, player)
                    || player.getUUID().equals(AndersonFactionFollow.leaderId())) {
                player.displayClientMessage(msg, true);
            }
        }
    }

    /** 机器人激活后若已在跟随，确保客户端拿到最新阵营（职业模板已改）。 */
    public static void onRobotActivated(ServerPlayer robot) {
        if (!AndersonFactionFollow.isActive() || robot == null) {
            return;
        }
        AndersonFactionFollowS2CPayload.syncAll();
        if (AndersonFactionFollow.leaderRole() != null) {
            robot.displayClientMessage(
                    Component.translatable(
                                    "message.qihai.anderson.faction_follow",
                                    AndersonFactionFollow.leaderRole().getName())
                            .withStyle(ChatFormatting.AQUA),
                    true);
        }
    }
}
