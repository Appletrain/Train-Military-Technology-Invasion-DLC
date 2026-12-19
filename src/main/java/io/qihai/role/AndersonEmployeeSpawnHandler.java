package io.qihai.role;

import io.qihai.QihaiMod;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.api.RoleSelectionRules;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.events.OnGamePlayerRolesConfirm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 安德森员工刷新规则：
 * <ul>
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

        int addedKiller = 0;
        int addedVigilante = 0;
        if (extraKiller != null && !convertible.isEmpty()) {
            roleAssignments.put(convertible.remove(0), extraKiller);
            addedKiller = 1;
        }
        SRERole extraVigilante = pickExtraVigilante(roleAssignments);
        if (extraVigilante != null && !convertible.isEmpty()) {
            roleAssignments.put(convertible.remove(0), extraVigilante);
            addedVigilante = 1;
        }

        QihaiMod.LOGGER.info(
                "Anderson Employee present: stripped {} other neutrals, added killer={}, vigilante={}",
                strippedNeutrals, addedKiller, addedVigilante);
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
        if (role.isOtherModeRole()) {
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
        return RoleSelectionRules.drawAdditional(assignments.values(),
                role -> !role.isNeutrals() && !role.isNeutralForKiller() && role.canUseKiller()
                        && !role.isInnocent() && role != TMMRoles.CIVILIAN);
    }

    private static SRERole pickExtraVigilante(Map<Player, SRERole> assignments) {
        return RoleSelectionRules.drawAdditional(assignments.values(), SRERole::isVigilanteTeam);
    }
}
