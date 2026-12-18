package io.qihai.role;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.content.item.EmployeeCardItem;
import io.qihai.register.QihaiRoles;
import io.qihai.role.falcon.FalconSquad;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.harpymodloader.events.ModdedRoleRemoved;

import java.util.UUID;

/**
 * 场上存在存活的安德森员工时：警长阵营玩家改变身份，在原地掉落一张一级员工卡。
 * <p>
 * 该掉落工卡仅安德森员工可见、可拾取，并在员工视角发光；被征召为猎鹰小队时不掉落。后续扩展内容待定。
 */
public final class AndersonSheriffCardDropHandler {

    private AndersonSheriffCardDropHandler() {
    }

    public static void register() {
        ModdedRoleRemoved.EVENT.register(AndersonSheriffCardDropHandler::onRoleRemoved);
    }

    private static void onRoleRemoved(Player player, SRERole oldRole) {
        if (!(player instanceof ServerPlayer serverPlayer) || oldRole == null || !oldRole.isVigilanteTeam()) {
            return;
        }
        if (FalconSquad.isRecruiting()) {
            return;
        }
        if (!(serverPlayer.level() instanceof ServerLevel level) || !GameUtils.isGameRunning(level)) {
            return;
        }
        if (!hasAliveAndersonEmployee(level)) {
            return;
        }

        ItemStack card = EmployeeCardItem.createEmployeeOnlyDrop(1);
        ItemEntity dropped = serverPlayer.drop(card, false);
        if (dropped != null) {
            // 配合 isInvisibleTo：非员工视为完全隐身；员工可见且发光
            dropped.setInvisible(true);
            dropped.setGlowingTag(true);
        }
    }

    private static boolean hasAliveAndersonEmployee(ServerLevel level) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null || QihaiRoles.ANDERSON_EMPLOYEE == null) {
            return false;
        }
        for (UUID id : game.getAllWithRole(QihaiRoles.ANDERSON_EMPLOYEE)) {
            Player p = level.getPlayerByUUID(id);
            if (PlayerParticipation.isActive(p)) {
                return true;
            }
        }
        return false;
    }
}
