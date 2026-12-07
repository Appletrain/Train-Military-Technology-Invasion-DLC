package io.qihai.client;

import io.qihai.register.QihaiRoles;
import io.qihai.role.AndersonEmployeeCandleHandler;
import io.qihai.role.AndersonEmployeeRoleData;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.event.client.RoleInstinctEvents;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.world.entity.player.Player;

/**
 * Habitrain 声明式直觉无法覆盖的自定义高亮：
 * 员工尸体（已激活潜伏机器人）、近距警长阵营尸体（员工）、双方看见出生点蜡烛。
 * 员工 ↔ 潜伏机器人存活互透见 {@link io.qihai.role.QihaiRoleClientExtensionProvider}。
 */
public final class AndersonInstinctRegister {

    /** 员工尸体青色高亮（ARGB）。 */
    public static final int EMPLOYEE_BODY_CYAN = 0xFF00FFFF;
    /** 复活点白色蜡烛透视（ARGB）。不用 0xFFFFFFFF，避免被当成“无高亮”。 */
    public static final int SPAWN_CANDLE = 0xFFF4F4F4;

    private AndersonInstinctRegister() {
    }

    public static void register() {
        // 员工 ↔ 潜伏机器人 存活互透已迁至 Habitrain role_client_extensions（声明式 instinct）。
        // 此处仅保留无法用声明式表达的目标：蜡烛 / 警长尸 / 员工尸。
        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(
                QihaiRoles.ANDERSON_EMPLOYEE_ID,
                (client, viewer, target, hasInstinct) -> candleHighlight(target));
        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(
                QihaiRoles.ANDERSON_EMPLOYEE_ID,
                (client, viewer, target, hasInstinct) -> sheriffBodyHighlight(viewer, target));

        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(
                QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID,
                (client, viewer, target, hasInstinct) -> {
                    if (!(target instanceof PlayerBodyEntity body)) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    PlayerBodyEntityComponent bodyComp = PlayerBodyEntityComponent.KEY.get(body);
                    if (bodyComp != null
                            && QihaiRoles.ANDERSON_EMPLOYEE_ID.equals(bodyComp.playerRole)) {
                        return TrueFalseAndCustomResult.custom(EMPLOYEE_BODY_CYAN);
                    }
                    return TrueFalseAndCustomResult.pass();
                });
        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(
                QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT_ID,
                (client, viewer, target, hasInstinct) -> candleHighlight(target));
    }

    private static TrueFalseAndCustomResult<Integer> sheriffBodyHighlight(Player viewer,
            net.minecraft.world.entity.Entity target) {
        if (!(target instanceof PlayerBodyEntity body) || viewer == null) {
            return TrueFalseAndCustomResult.pass();
        }
        double range = AndersonEmployeeRoleData.PROXIMITY_SCAN_RANGE;
        if (viewer.distanceToSqr(body) > range * range) {
            return TrueFalseAndCustomResult.pass();
        }
        PlayerBodyEntityComponent bodyComp = PlayerBodyEntityComponent.KEY.get(body);
        if (bodyComp == null || bodyComp.playerRole == null) {
            return TrueFalseAndCustomResult.pass();
        }
        SRERole role = TMMRoles.getRole(bodyComp.playerRole);
        if (role != null && role.isVigilanteTeam()) {
            return TrueFalseAndCustomResult.custom(EMPLOYEE_BODY_CYAN);
        }
        return TrueFalseAndCustomResult.pass();
    }

    private static TrueFalseAndCustomResult<Integer> candleHighlight(net.minecraft.world.entity.Entity target) {
        if (AndersonEmployeeCandleHandler.isCandleMarker(target)) {
            return TrueFalseAndCustomResult.custom(SPAWN_CANDLE);
        }
        return TrueFalseAndCustomResult.pass();
    }
}
