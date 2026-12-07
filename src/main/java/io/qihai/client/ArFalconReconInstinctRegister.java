package io.qihai.client;

import io.qihai.register.QihaiRoles;
import io.qihai.role.falcon.ArFalconReconVisionTracker;
import io.qihai.role.falcon.FalconSquad;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.event.client.RoleInstinctEvents;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 侦查视觉：
 * <ul>
 *   <li>被动：场上有存活侦查时，所有 AR 猎鹰互相透视</li>
 *   <li>高效骇入：10 秒内所有 AR 透视 25 格内玩家</li>
 * </ul>
 * 侦查死亡且场上无存活侦查时，被动互透失效。
 */
public final class ArFalconReconInstinctRegister {

    private ArFalconReconInstinctRegister() {
    }

    public static void register() {
        for (ResourceLocation id : falconRoleIds()) {
            if (id == null) {
                continue;
            }
            RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(id, ArFalconReconInstinctRegister::highlight);
        }
    }

    private static ResourceLocation[] falconRoleIds() {
        return new ResourceLocation[]{
                QihaiRoles.AR_FALCON_ASSAULT_ID,
                QihaiRoles.AR_FALCON_DEADSHOT_ID,
                QihaiRoles.AR_FALCON_THUNDER_ID,
                QihaiRoles.AR_FALCON_BLITZ_ID,
                QihaiRoles.AR_FALCON_RECON_ID
        };
    }

    private static TrueFalseAndCustomResult<Integer> highlight(
            Minecraft client, LocalPlayer viewer, net.minecraft.world.entity.Entity target, boolean hasInstinct) {
        if (!(target instanceof Player other) || other == viewer) {
            return TrueFalseAndCustomResult.pass();
        }
        if (SREClient.gameComponent == null) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!GameUtils.isPlayerAliveAndSurvival(other)) {
            return TrueFalseAndCustomResult.pass();
        }

        // 主动：高效骇入 — 25 格内所有存活玩家
        if (ArFalconReconClientVision.isHackActive()) {
            double range = ArFalconReconVisionTracker.HACK_SEE_RANGE;
            if (viewer.distanceToSqr(other) <= range * range) {
                return TrueFalseAndCustomResult.custom(highlightColor(other));
            }
        }

        // 被动：有存活侦查时 AR 互透
        if (hasLivingRecon(client) && isFalcon(other)) {
            return TrueFalseAndCustomResult.custom(highlightColor(other));
        }

        return TrueFalseAndCustomResult.pass();
    }

    private static boolean hasLivingRecon(Minecraft client) {
        if (client.level == null || SREClient.gameComponent == null) {
            return false;
        }
        for (Player p : client.level.players()) {
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            if (SREClient.gameComponent.isRole(p, QihaiRoles.AR_FALCON_RECON)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFalcon(Player player) {
        if (SREClient.gameComponent == null) {
            return false;
        }
        SRERole role = SREClient.gameComponent.getRole(player);
        return FalconSquad.isMember(role);
    }

    private static int highlightColor(Player other) {
        if (SREClient.gameComponent == null) {
            return 0xFF2E7D5B;
        }
        SRERole role = SREClient.gameComponent.getRole(other);
        if (role != null) {
            return role.color();
        }
        return QihaiRoles.AR_FALCON_RECON != null
                ? QihaiRoles.AR_FALCON_RECON.color()
                : 0xFF2E7D5B;
    }
}
