package io.qihai.role.lasthope;

import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.component.DeathPenaltyComponent;
import org.agmas.noellesroles.component.ModComponents;

import java.util.Collection;
import java.util.UUID;

/**
 * 希望时刻：死亡玩家视野强制锁定在「最后的希望」身上（亡命徒难民时刻同款 DeathPenalty 镜头）。
 * 客户端统一皮肤由 {@link io.qihai.client.LastHopeAppearanceClient} 处理。
 */
public final class LastHopeSpectatorLockHandler {

    private LastHopeSpectatorLockHandler() {
    }

    public static void register() {
        OnPlayerDeath.EVENT.register((player, deathReason) -> {
            if (!(player instanceof ServerPlayer sp)) {
                return;
            }
            if (!LastHopeRedemptionHandler.isActive()) {
                return;
            }
            // 「最后的希望」本人死亡会取消希望时刻，不施加旁观锁定
            if (LastHopeRedemptionHandler.isActive(sp.getUUID())) {
                return;
            }
            applyLock(sp);
        });
    }

    /** 希望时刻开始：对已旁观玩家施加镜头锁定。 */
    public static void lockAllSpectators(MinecraftServer server) {
        if (server == null || !LastHopeRedemptionHandler.isActive()) {
            return;
        }
        ServerPlayer lastHope = LastHopeRedemptionHandler.findActiveLastHope(server);
        if (lastHope == null) {
            return;
        }
        for (ServerPlayer spectator : server.getPlayerList().getPlayers()) {
            if (spectator == null || spectator.getUUID().equals(lastHope.getUUID())) {
                continue;
            }
            if (!GameUtils.isPlayerSpectator(spectator) && PlayerParticipation.isActive(spectator)) {
                continue;
            }
            applyLock(spectator, lastHope, true);
        }
    }

    /** 希望时刻结束：清除指向指定「最后的希望」的旁观镜头惩罚。 */
    public static void clearLocks(MinecraftServer server, Collection<UUID> hopeIds) {
        if (server == null || hopeIds == null || hopeIds.isEmpty()) {
            return;
        }
        for (ServerPlayer spectator : server.getPlayerList().getPlayers()) {
            if (spectator == null) {
                continue;
            }
            DeathPenaltyComponent penalty = ModComponents.DEATH_PENALTY.getNullable(spectator);
            if (penalty == null || !penalty.hasPenalty()) {
                continue;
            }
            if (penalty.limitCameraUUID == null || !hopeIds.contains(penalty.limitCameraUUID)) {
                continue;
            }
            spectator.displayClientMessage(
                    Component.translatable("message.noellesroles.penalty.unlimit")
                            .withStyle(ChatFormatting.GREEN),
                    true);
            spectator.sendSystemMessage(
                    Component.translatable("message.noellesroles.penalty.unlimit")
                            .withStyle(ChatFormatting.GREEN));
            penalty.init();
        }
    }

    public static void clearLocks(MinecraftServer server, UUID hopeId) {
        if (hopeId == null) {
            return;
        }
        clearLocks(server, java.util.List.of(hopeId));
    }

    private static void applyLock(ServerPlayer victim) {
        MinecraftServer server = victim.getServer();
        if (server == null) {
            return;
        }
        ServerPlayer lastHope = LastHopeRedemptionHandler.findActiveLastHope(server);
        if (lastHope == null) {
            return;
        }
        applyLock(victim, lastHope, true);
    }

    private static void applyLock(ServerPlayer victim, ServerPlayer lastHope, boolean notify) {
        if (victim == null || lastHope == null || victim.getUUID().equals(lastHope.getUUID())) {
            return;
        }
        DeathPenaltyComponent penalty = ModComponents.DEATH_PENALTY.get(victim);
        // 已锁定在同一目标上则跳过，避免重复刷屏
        if (penalty.hasPenalty()
                && lastHope.getUUID().equals(penalty.limitCameraUUID)) {
            return;
        }
        penalty.setPenaltyWithCameraLimit(-1, lastHope, true);
        if (!notify) {
            return;
        }
        victim.sendSystemMessage(
                Component.translatable("message.qihai.last_hope.penalty.limit")
                        .withStyle(ChatFormatting.RED));
        victim.displayClientMessage(
                Component.translatable("message.qihai.last_hope.penalty.limit")
                        .withStyle(ChatFormatting.RED),
                true);
        if (victim.hasPermissions(2)) {
            victim.sendSystemMessage(
                    Component.translatable("message.noellesroles.admin.free_cam_hint")
                            .withStyle(ChatFormatting.YELLOW));
        }
    }

    /** 供测试 / 调试：当前死亡惩罚镜头是否指向希望时刻的「最后的希望」。 */
    public static boolean isLockedToLastHope(Player player) {
        if (player == null || !LastHopeRedemptionHandler.isActive()) {
            return false;
        }
        DeathPenaltyComponent penalty = ModComponents.DEATH_PENALTY.getNullable(player);
        if (penalty == null || !penalty.hasPenalty() || penalty.limitCameraUUID == null) {
            return false;
        }
        return LastHopeRedemptionHandler.isActive(penalty.limitCameraUUID);
    }
}
