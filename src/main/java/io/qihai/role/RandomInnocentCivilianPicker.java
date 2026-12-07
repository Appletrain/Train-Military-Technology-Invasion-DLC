package io.qihai.role;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.exmo.sre.repair.role.RepairRole;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.Harpymodloader;
import org.agmas.harpymodloader.SREDisableManager;
import org.agmas.harpymodloader.modded_murder.RoleAssignmentPool;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * 抽取随机无辜者身份（非警长阵营平民向）：
 * <ul>
 *   <li>不可与本局已有身份重复</li>
 *   <li>排除地图绑定身份（{@link SRERole#isSpecialMapRole()}）</li>
 *   <li>排除角色绑定身份（有关联 / 被关联职业）</li>
 * </ul>
 * 抽空时返回 {@code null}，调用方可回落为普通平民。
 */
public final class RandomInnocentCivilianPicker {

    private RandomInnocentCivilianPicker() {
    }

    @Nullable
    public static SRERole pick(Map<Player, SRERole> assignments) {
        RoleAssignmentPool pool = RoleAssignmentPool.create("RandomInnocentCivilian",
                role -> !Harpymodloader.VANNILA_ROLES.contains(role)
                        && !role.isOtherModeRole()
                        && !(role instanceof RepairRole)
                        && !role.isVigilanteTeam()
                        && !role.canUseKiller()
                        && !role.isNeutrals()
                        && role.isInnocent()
                        && role != TMMRoles.CIVILIAN
                        && !role.isSpecialMapRole()
                        && !role.hasOccupationRole()
                        && !role.hasOccupationedRole()
                        && !SREDisableManager.isRoleDisabled(role));
        return pool.selectRole(role -> notAlreadyAssigned(role, assignments));
    }

    /** 抽随机无辜者；池空则回落普通平民。 */
    public static SRERole pickOrCivilian(Map<Player, SRERole> assignments) {
        SRERole picked = pick(assignments);
        return picked != null ? picked : TMMRoles.CIVILIAN;
    }

    private static boolean notAlreadyAssigned(SRERole role, Map<Player, SRERole> assignments) {
        if (role == null) {
            return false;
        }
        return assignments.values().stream()
                .noneMatch(r -> r != null && r.identifier().equals(role.identifier()));
    }
}
