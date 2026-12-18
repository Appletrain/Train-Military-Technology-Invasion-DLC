package io.qihai.role.lasthope;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 救赎时刻期间：除「最后的希望」外，速度与海豚的恩惠不生效
 * （含潜水头盔等装备每 tick 重新施加的效果；由 tick 清除 + {@code addEffect} 拦截共同保证）。
 */
public final class LastHopeEffectSuppressHandler {

    private LastHopeEffectSuppressHandler() {
    }

    public static void register() {
        // START：在本 tick 实体行动前清掉上一 tick 装备尾迹
        ServerTickEvents.START_SERVER_TICK.register(LastHopeEffectSuppressHandler::stripAll);
        // END：实体 inventoryTick 后再清一次，避免装备效果残留到下 tick
        ServerTickEvents.END_SERVER_TICK.register(LastHopeEffectSuppressHandler::stripAll);
    }

    /**
     * 是否应拦截/清除该实体的速度或海豚恩惠。
     * 仅救赎时刻、且目标不是存活的「最后的希望」。
     */
    public static boolean shouldSuppress(@Nullable LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        if (!LastHopeRedemptionHandler.isActive()) {
            return false;
        }
        if (!PlayerParticipation.isActive(player)) {
            return false;
        }
        if (QihaiRoles.LAST_HOPE == null) {
            return true;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game == null || !game.isRole(player, QihaiRoles.LAST_HOPE);
    }

    /** 装备 / 技能试图施加时调用：拦截速度与海豚恩惠。 */
    public static boolean shouldBlockAdd(@Nullable LivingEntity entity, @Nullable MobEffectInstance instance) {
        if (instance == null || !shouldSuppress(entity)) {
            return false;
        }
        return instance.is(MobEffects.MOVEMENT_SPEED) || instance.is(MobEffects.DOLPHINS_GRACE);
    }

    private static void stripAll(MinecraftServer server) {
        if (!LastHopeRedemptionHandler.isActive()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!GameUtils.isGameRunning(player)) {
                continue;
            }
            if (!shouldSuppress(player)) {
                continue;
            }
            if (player.hasEffect(MobEffects.MOVEMENT_SPEED)) {
                player.removeEffect(MobEffects.MOVEMENT_SPEED);
            }
            if (player.hasEffect(MobEffects.DOLPHINS_GRACE)) {
                player.removeEffect(MobEffects.DOLPHINS_GRACE);
            }
        }
    }
}
