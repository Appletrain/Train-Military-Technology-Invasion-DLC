package io.qihai.role;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.exmo.sre.repair.role.RepairRole;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.Harpymodloader;
import org.agmas.harpymodloader.SREDisableManager;
import org.agmas.harpymodloader.events.OnGamePlayerRolesConfirm;
import org.agmas.harpymodloader.modded_murder.RoleAssignmentPool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 安德森员工刷新规则：
 * <ul>
 *   <li>人数不足 {@link AndersonEmployeeRole#NATURAL_SPAWN_MIN_PLAYERS} 时，
 *       非强制分配的安德森员工改为平民（{@code /forceRole} / 预定保留）</li>
 *   <li>本局出现安德森员工时，清除其他中立职业（改为随机平民身份）</li>
 *   <li>额外从平民位刷新 1 名杀手 + 1 名警长阵营职业</li>
 * </ul>
 */
public final class AndersonEmployeeSpawnHandler {

    private AndersonEmployeeSpawnHandler() {
    }

    public static void register() {
        OnGamePlayerRolesConfirm.EVENT.register(AndersonEmployeeSpawnHandler::onRolesConfirm);
    }

    private static void onRolesConfirm(ServerLevel serverWorld, Map<Player, SRERole> roleAssignments) {
        demoteUnforcedAndersonBelowMinPlayers(roleAssignments);

        boolean hasAnderson = roleAssignments.values().stream()
                .anyMatch(AndersonEmployeeSpawnHandler::isAndersonEmployee);
        if (!hasAnderson) {
            return;
        }

        // 1) 其他中立 → 随机无辜者身份（不可重复；排除地图/角色绑定；抽空回落普通平民）
        int strippedNeutrals = 0;
        for (Map.Entry<Player, SRERole> entry : roleAssignments.entrySet()) {
            SRERole role = entry.getValue();
            if (isOtherNeutral(role)) {
                entry.setValue(RandomInnocentCivilianPicker.pickOrCivilian(roleAssignments));
                strippedNeutrals++;
            }
        }

        // 2) 从可替换的平民位额外刷杀手 / 警长
        List<Player> convertible = new ArrayList<>();
        for (Map.Entry<Player, SRERole> entry : roleAssignments.entrySet()) {
            if (isConvertibleCivilianSlot(entry.getValue())) {
                convertible.add(entry.getKey());
            }
        }
        RandomSource random = serverWorld.getRandom();
        Collections.shuffle(convertible, new java.util.Random(random.nextLong()));

        SRERole extraKiller = pickExtraKiller(roleAssignments);
        SRERole extraVigilante = pickExtraVigilante(roleAssignments);

        int addedKiller = 0;
        int addedVigilante = 0;
        if (extraKiller != null && !convertible.isEmpty()) {
            roleAssignments.put(convertible.remove(0), extraKiller);
            addedKiller = 1;
        }
        if (extraVigilante != null && !convertible.isEmpty()) {
            roleAssignments.put(convertible.remove(0), extraVigilante);
            addedVigilante = 1;
        }

        QihaiMod.LOGGER.info(
                "Anderson Employee present: stripped {} other neutrals, added killer={}, vigilante={}",
                strippedNeutrals, addedKiller, addedVigilante);
    }

    /**
     * 人数不足时：非强制分配的安德森员工降为平民。
     */
    private static void demoteUnforcedAndersonBelowMinPlayers(Map<Player, SRERole> roleAssignments) {
        if (roleAssignments.size() >= AndersonEmployeeRole.NATURAL_SPAWN_MIN_PLAYERS) {
            return;
        }
        Map<UUID, SRERole> forced = Harpymodloader.FORCED_MODDED_ROLE_FLIP;
        int demoted = 0;
        for (Map.Entry<Player, SRERole> entry : roleAssignments.entrySet()) {
            if (!isAndersonEmployee(entry.getValue())) {
                continue;
            }
            SRERole forcedRole = forced == null ? null : forced.get(entry.getKey().getUUID());
            if (forcedRole != null && isAndersonEmployee(forcedRole)) {
                continue;
            }
            entry.setValue(RandomInnocentCivilianPicker.pickOrCivilian(roleAssignments));
            demoted++;
        }
        if (demoted > 0) {
            QihaiMod.LOGGER.info(
                    "Anderson Employee demoted to random innocent (players={}, need>={}, demoted={})",
                    roleAssignments.size(), AndersonEmployeeRole.NATURAL_SPAWN_MIN_PLAYERS, demoted);
        }
    }

    private static boolean isAndersonEmployee(SRERole role) {
        return role != null && role.identifier().equals(QihaiRoles.ANDERSON_EMPLOYEE_ID);
    }

    private static boolean isLurkingDisguiseRobot(SRERole role) {
        return role != null && role.identifier().equals(QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID);
    }

    /** 与谋杀模式中立池判定一致，但排除安德森员工 / 潜伏伪装机器人本人。 */
    private static boolean isOtherNeutral(SRERole role) {
        if (role == null || isAndersonEmployee(role) || isLurkingDisguiseRobot(role)
                || role == TMMRoles.CIVILIAN) {
            return false;
        }
        if (role.isOtherModeRole() || role instanceof RepairRole) {
            return false;
        }
        return role.isNeutrals() || (!role.canUseKiller() && !role.isInnocent());
    }

    private static boolean isConvertibleCivilianSlot(SRERole role) {
        if (role == null || isAndersonEmployee(role) || isLurkingDisguiseRobot(role)) {
            return false;
        }
        return role.isInnocent() && !role.isVigilanteTeam() && !role.canUseKiller() && !role.isNeutrals();
    }

    private static SRERole pickExtraKiller(Map<Player, SRERole> assignments) {
        RoleAssignmentPool pool = RoleAssignmentPool.create("AndersonExtraKiller",
                role -> !Harpymodloader.VANNILA_ROLES.contains(role)
                        && !role.isOtherModeRole()
                        && !(role instanceof RepairRole)
                        && !role.isNeutrals()
                        && !role.isNeutralForKiller()
                        && role.canUseKiller()
                        && !role.isInnocent()
                        && role != TMMRoles.CIVILIAN
                        && !SREDisableManager.isRoleDisabled(role));
        return pool.selectRole(role -> underRoundMax(role, assignments));
    }

    private static SRERole pickExtraVigilante(Map<Player, SRERole> assignments) {
        RoleAssignmentPool pool = RoleAssignmentPool.create("AndersonExtraVigilante",
                role -> !Harpymodloader.VANNILA_ROLES.contains(role)
                        && role.isVigilanteTeam()
                        && !role.isOtherModeRole()
                        && !(role instanceof RepairRole)
                        && !SREDisableManager.isRoleDisabled(role));
        return pool.selectRole(role -> underRoundMax(role, assignments));
    }

    private static boolean underRoundMax(SRERole role, Map<Player, SRERole> assignments) {
        int max = Harpymodloader.ROLE_MAX.getOrDefault(role.identifier(), 1);
        if (max <= 0) {
            return false;
        }
        long already = assignments.values().stream()
                .filter(r -> r != null && r.identifier().equals(role.identifier()))
                .count();
        return already < max;
    }
}
