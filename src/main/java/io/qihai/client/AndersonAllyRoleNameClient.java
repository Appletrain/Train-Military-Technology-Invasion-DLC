package io.qihai.client;

import io.qihai.register.QihaiRoles;
import io.qihai.role.falcon.FalconSquad;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.event.client.OnRenderRoleName;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.utils.RoleUtils;

/**
 * 安德森员工、已激活潜伏机器人、猎鹰小队互相靠近时，
 * 像杀手阵营一样显示对方职业名，标记显示为「公司资产」。
 */
@Environment(EnvType.CLIENT)
public final class AndersonAllyRoleNameClient {

    private AndersonAllyRoleNameClient() {
    }

    public static void register() {
        OnRenderRoleName.RENDER_PLAYER_ROLE.register((self, target, context, tickCounter, font) -> {
            if (!canSeeAllyIdentity(self, target)) {
                return TrueFalseAndCustomResult.pass();
            }
            SRERole targetRole = SREClient.gameComponent.getRole(target);
            if (targetRole == null) {
                return TrueFalseAndCustomResult.pass();
            }
            return TrueFalseAndCustomResult.custom(RoleUtils.getRoleName(targetRole.identifier()));
        });
        OnRenderRoleName.RENDER_PLAYER_COHORT.register((self, target, context, tickCounter, font) -> {
            if (!canSeeAllyIdentity(self, target)) {
                return TrueFalseAndCustomResult.pass();
            }
            return TrueFalseAndCustomResult.custom(Component.translatable("hud.qihai.anderson.ally_tag"));
        });
    }

    private static boolean canSeeAllyIdentity(Player self, Player target) {
        if (self == null || target == null || SREClient.gameComponent == null) {
            return false;
        }
        if (!SREClient.isPlayerAliveAndInSurvival()) {
            return false;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(target)) {
            return false;
        }
        return isAndersonAlly(self) && isAndersonAlly(target);
    }

    /** 员工 / 已激活潜伏机器人 / 任一猎鹰小队成员。 */
    private static boolean isAndersonAlly(Player player) {
        SRERole role = SREClient.gameComponent.getRole(player);
        if (role == null) {
            return false;
        }
        if (FalconSquad.isMember(role)) {
            return true;
        }
        if (QihaiRoles.ANDERSON_EMPLOYEE != null
                && role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID)) {
            return true;
        }
        // 激活后真实职业才是潜伏机器人；未激活时为伪装身份，不会命中
        return QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT != null
                && role.identifier().equals(QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID);
    }
}
