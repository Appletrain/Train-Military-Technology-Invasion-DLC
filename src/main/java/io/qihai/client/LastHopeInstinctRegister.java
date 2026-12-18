package io.qihai.client;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.event.client.RoleInstinctEvents;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.world.entity.player.Player;

/**
 * 「最后的希望」常驻透视：125 格内其他存活玩家，颜色为身份色。
 */
public final class LastHopeInstinctRegister {

    public static final double SEE_RANGE = 125.0;

    private LastHopeInstinctRegister() {
    }

    public static void register() {
        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(
                QihaiRoles.LAST_HOPE_ID,
                (client, viewer, target, hasInstinct) -> {
                    if (!(target instanceof Player other) || other == viewer) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    if (QihaiRoles.LAST_HOPE == null) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    if (!PlayerParticipation.isActive(viewer)
                            || !PlayerParticipation.isActive(other)) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    if (viewer.distanceToSqr(other) > SEE_RANGE * SEE_RANGE) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    return TrueFalseAndCustomResult.custom(QihaiRoles.LAST_HOPE.color());
                });
    }
}
