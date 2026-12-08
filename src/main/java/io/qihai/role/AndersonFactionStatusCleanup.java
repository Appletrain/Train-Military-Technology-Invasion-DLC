package io.qihai.role;

import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.register.QihaiRoles;
import io.qihai.role.falcon.ArFalconAssaultRoleData;
import io.qihai.role.falcon.ArFalconBlitzRoleData;
import io.qihai.role.falcon.ArFalconDeadshotRoleData;
import io.qihai.role.falcon.ArFalconThunderRoleData;
import io.qihai.role.falcon.FalconSquad;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 游戏结束（及开局）时清除安德森员工 / 潜伏机器人 / 猎鹰小队相关的发光与药水效果，
 * 避免局外残留缓慢、速度、定身、发光等状态。
 */
public final class AndersonFactionStatusCleanup {

    private AndersonFactionStatusCleanup() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(AndersonFactionStatusCleanup::cleanup);
        OnGameEnd.EVENT.register((level, game) -> cleanup(level));
    }

    public static void cleanup(ServerLevel level) {
        if (level == null || level.getServer() == null) {
            return;
        }
        boolean glowWasActive = AndersonAllyGlowHandler.wasActive();
        AndersonAllyGlowHandler.clearState();

        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            boolean faction = isAndersonFactionPlayer(game, player)
                    || hadFactionRoleData(player)
                    || AndersonGroupOverloadBuff.isActive(player);
            clearRoleDatas(player);
            stripThunderRoot(player);
            if (glowWasActive || faction) {
                stripFactionEffects(player);
            }
        }
        AndersonGroupOverloadBuff.clearAll();
    }

    private static boolean isAndersonFactionPlayer(SREGameWorldComponent game, ServerPlayer player) {
        if (AndersonLurkingDisguiseTracker.isActivated(player)
                || AndersonLurkingDisguiseTracker.isActivatable(player)) {
            return true;
        }
        if (game == null) {
            return false;
        }
        if (QihaiRoles.ANDERSON_EMPLOYEE != null && game.isRole(player, QihaiRoles.ANDERSON_EMPLOYEE)) {
            return true;
        }
        if (QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT != null
                && game.isRole(player, QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT)) {
            return true;
        }
        SRERole role = game.getRole(player);
        return FalconSquad.isMember(role);
    }

    private static boolean hadFactionRoleData(ServerPlayer player) {
        return RoleData.getNullable(AndersonEmployeeRoleData.class, player) != null
                || RoleData.getNullable(AndersonLurkingDisguiseRobotRoleData.class, player) != null
                || RoleData.getNullable(ArFalconAssaultRoleData.class, player) != null
                || RoleData.getNullable(ArFalconDeadshotRoleData.class, player) != null
                || RoleData.getNullable(ArFalconThunderRoleData.class, player) != null
                || RoleData.getNullable(ArFalconBlitzRoleData.class, player) != null;
    }

    private static void clearRoleDatas(ServerPlayer player) {
        clearOne(RoleData.getNullable(AndersonEmployeeRoleData.class, player));
        clearOne(RoleData.getNullable(AndersonLurkingDisguiseRobotRoleData.class, player));
        clearOne(RoleData.getNullable(ArFalconAssaultRoleData.class, player));
        clearOne(RoleData.getNullable(ArFalconDeadshotRoleData.class, player));
        clearOne(RoleData.getNullable(ArFalconThunderRoleData.class, player));
        clearOne(RoleData.getNullable(ArFalconBlitzRoleData.class, player));
    }

    private static void clearOne(RoleData data) {
        if (data != null) {
            data.clear();
        }
    }

    private static void stripThunderRoot(ServerPlayer player) {
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, ModEffects.MOVE_BANED, ArFalconThunderRoleData.ROOT_EFFECT_OWNER);
    }

    private static void stripFactionEffects(ServerPlayer player) {
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, MobEffects.MOVEMENT_SPEED, ArFalconAssaultRoleData.EFFECT_OWNER);
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, MobEffects.MOVEMENT_SPEED, ArFalconBlitzRoleData.EFFECT_OWNER);
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, MobEffects.MOVEMENT_SLOWDOWN, ArFalconBlitzRoleData.EFFECT_OWNER);
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, MobEffects.INVISIBILITY, ArFalconDeadshotRoleData.EFFECT_OWNER);
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, MobEffects.MOVEMENT_SLOWDOWN, ArFalconDeadshotRoleData.EFFECT_OWNER);
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, ModEffects.USED_BANED, ArFalconThunderRoleData.CASTER_EFFECT_OWNER);
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, MobEffects.MOVEMENT_SLOWDOWN, ArFalconThunderRoleData.CASTER_EFFECT_OWNER);
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, ModEffects.MOVE_BANED, AndersonEmployeeSummonHandler.CHANNEL_EFFECT_OWNER);
        if (player.hasGlowingTag()) {
            player.setGlowingTag(false);
        }
        EffectOwnershipApi.releaseAndRemoveIfOwned(
                player, MobEffects.GLOWING, AndersonAllyGlowHandler.EFFECT_OWNER);
    }
}
