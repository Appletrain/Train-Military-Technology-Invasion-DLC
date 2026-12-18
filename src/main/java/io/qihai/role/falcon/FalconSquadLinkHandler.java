package io.qihai.role.falcon;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.register.QihaiRoles;
import io.qihai.role.AndersonLurkingDisguiseTracker;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.event.OnDeathWithBody;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 猎鹰小队与指挥官绑定：
 * <ul>
 *   <li>未激活潜伏机器人时：安德森员工死亡 → 猎鹰解散</li>
 *   <li>已激活潜伏机器人后：员工死亡不影响猎鹰，并通知机器人；潜伏机器人死亡 → 猎鹰解散</li>
 * </ul>
 * 解散时：保持猎鹰身份强制死亡；尸体不可复活（不再还原召唤前身份）。
 */
public final class FalconSquadLinkHandler {

    /** 即将生成的猎鹰解散尸体：标记为不可复活。 */
    private static final Set<UUID> PENDING_UNREVIVABLE = new HashSet<>();
    private static boolean dissolving;

    private FalconSquadLinkHandler() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(level -> clear());

        OnDeathWithBody.EVENT.register(FalconSquadLinkHandler::onDeathWithBody);
        OnPlayerDeath.EVENT.register(FalconSquadLinkHandler::onPlayerDeath);
    }

    public static void clear() {
        PENDING_UNREVIVABLE.clear();
        dissolving = false;
    }

    private static void onPlayerDeath(Player player, ResourceLocation deathReason) {
        if (dissolving || !(player instanceof ServerPlayer victim)) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(victim.level());
        if (game == null) {
            return;
        }
        SRERole role = game.getRole(victim);
        if (role == null) {
            return;
        }

        // 已激活的潜伏伪装机器人死亡 → 解散猎鹰
        if (isActivatedLurkingCommander(victim, role)) {
            dissolveSquad(victim.serverLevel(), victim);
            return;
        }

        // 安德森员工死亡（未移交指挥权时解散猎鹰）
        if (role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID)) {
            notifyActivatedRobots(victim.serverLevel(), victim);
            if (AndersonLurkingDisguiseTracker.hasActivatedRobot()) {
                return;
            }
            dissolveSquad(victim.serverLevel(), victim);
        }
    }

    private static boolean isActivatedLurkingCommander(ServerPlayer victim, SRERole role) {
        if (AndersonLurkingDisguiseTracker.isActivated(victim)) {
            return true;
        }
        return role.identifier().equals(QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID);
    }

    /** 仅通知已激活的潜伏机器人：安德森员工已阵亡。 */
    private static void notifyActivatedRobots(ServerLevel level, ServerPlayer employee) {
        if (!AndersonLurkingDisguiseTracker.hasActivatedRobot()) {
            return;
        }
        Component msg = Component.translatable(
                        "message.qihai.anderson.employee_fallen",
                        employee.getDisplayName())
                .withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : level.players()) {
            if (!PlayerParticipation.isActive(p)) {
                continue;
            }
            if (!AndersonLurkingDisguiseTracker.isActivated(p)) {
                continue;
            }
            p.displayClientMessage(msg, false);
        }
    }

    private static void onDeathWithBody(Player victim, Player killer, ResourceLocation deathReason,
            PlayerBodyEntity body) {
        if (victim == null || body == null) {
            return;
        }
        if (!PENDING_UNREVIVABLE.remove(victim.getUUID())) {
            return;
        }
        PlayerBodyEntityComponent bodyComp = PlayerBodyEntityComponent.KEY.get(body);
        bodyComp.isFakeBody = true;
        bodyComp.sync();
    }

    private static void dissolveSquad(ServerLevel level, ServerPlayer commander) {
        if (dissolving) {
            return;
        }
        dissolving = true;
        try {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (game == null) {
                return;
            }
            List<ServerPlayer> members = new ArrayList<>();
            for (ServerPlayer other : level.players()) {
                if (other == commander) {
                    continue;
                }
                SRERole role = game.getRole(other);
                if (FalconSquad.isMember(role)) {
                    members.add(other);
                }
            }
            if (members.isEmpty()) {
                return;
            }

            for (ServerPlayer member : members) {
                UUID id = member.getUUID();
                if (PlayerParticipation.isActive(member)) {
                    member.getInventory().clearContent();
                    PENDING_UNREVIVABLE.add(id);
                    // killer 用 null，避免指挥官已是旁观者时连带逻辑异常
                    GameUtils.forceKillPlayer(member, true, null, GameConstants.DeathReasons.GENERIC);
                } else {
                    markExistingBodyUnrevivable(member);
                }
            }

            Component msg = Component.translatable("message.qihai.anderson.squad_dissolve",
                    commander.getDisplayName()).withStyle(ChatFormatting.DARK_RED);
            for (ServerPlayer p : level.players()) {
                p.displayClientMessage(msg, false);
            }
        } finally {
            dissolving = false;
            PENDING_UNREVIVABLE.clear();
        }
    }

    private static void markExistingBodyUnrevivable(ServerPlayer member) {
        PlayerBodyEntity body = GameUtils.findPlayerBodyEntity(member);
        if (body == null) {
            return;
        }
        PlayerBodyEntityComponent bodyComp = PlayerBodyEntityComponent.KEY.get(body);
        bodyComp.isFakeBody = true;
        bodyComp.sync();
    }
}
