package io.qihai.client;

import io.qihai.register.QihaiRoles;
import io.qihai.role.falcon.ArFalconAssaultRoleData;
import io.wifi.starrailexpress.event.client.RoleInstinctEvents;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.world.entity.player.Player;

/**
 * 突击「猎鹰协议」激活期间：透视 25 格内其他存活玩家。
 */
public final class ArFalconAssaultInstinctRegister {

    private ArFalconAssaultInstinctRegister() {
    }

    public static void register() {
        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(
                QihaiRoles.AR_FALCON_ASSAULT_ID,
                (client, viewer, target, hasInstinct) -> {
                    if (!(target instanceof Player other) || other == viewer) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    if (!ArFalconAssaultRoleData.isSkillActive(viewer)) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    if (!PlayerParticipation.isActive(other)) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    double range = ArFalconAssaultRoleData.SEE_RANGE;
                    if (viewer.distanceToSqr(other) > range * range) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    int color = QihaiRoles.AR_FALCON_ASSAULT != null
                            ? QihaiRoles.AR_FALCON_ASSAULT.color()
                            : 0xFFC45C26;
                    return TrueFalseAndCustomResult.custom(color);
                });
    }
}
