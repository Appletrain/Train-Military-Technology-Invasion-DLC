package io.qihai.role.falcon;

import io.qihai.role.AndersonLurkingDisguiseTracker;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowPlayerDevoured;
import io.wifi.starrailexpress.event.AllowPlayerMarked;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * 猎鹰小队与安德森潜伏伪装机器人相关免疫：
 * <ul>
 *   <li>已激活机器人与猎鹰：清除非技能减速（关灯期间仍可奔跑）；仍受关灯黑暗/失明，不清除 DARKNESS</li>
 *   <li>未激活潜伏机器人：免疫标记与鹈鹕吞噬（无屏幕提示）</li>
 * </ul>
 */
public final class FalconAllyStatusImmunityHandler {

    private FalconAllyStatusImmunityHandler() {
    }

    public static void register() {
        AllowPlayerMarked.EVENT.register((marker, target) -> allowSkillOnTarget(target));
        AllowPlayerDevoured.EVENT.register((devourer, target) -> allowSkillOnTarget(target));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!PlayerParticipation.isActive(player)) {
                    continue;
                }
                if (!isStatusEffectImmuneTarget(player)) {
                    continue;
                }
                // 保留关灯黑暗/失明；仅清非技能减速，保证关灯期间可奔跑
                if (player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                        && !ArFalconBlitzRoleData.hasEndSkillSlowPenalty(player)
                        && !ArFalconDeadshotRoleData.isSkillActive(player)
                        && !ArFalconThunderRoleData.hasSkillSlowPenalty(player)) {
                    player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                }
            }
        });
    }

    /** @return {@code false} 阻止技能 */
    private static boolean allowSkillOnTarget(Player target) {
        if (!(target instanceof ServerPlayer serverTarget)) {
            return true;
        }
        if (!PlayerParticipation.isActive(serverTarget)) {
            return true;
        }
        if (AndersonLurkingDisguiseTracker.isActivatable(serverTarget)) {
            return false;
        }
        return !isStatusEffectImmuneTarget(serverTarget);
    }

    /** 已激活潜伏机器人或猎鹰小队（静默免疫标记/吞噬；清除非技能减速，不清除关灯黑暗）。 */
    private static boolean isStatusEffectImmuneTarget(ServerPlayer player) {
        if (AndersonLurkingDisguiseTracker.isActivated(player)) {
            return true;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null) {
            return false;
        }
        SRERole role = game.getRole(player);
        return FalconSquad.isMember(role);
    }
}
