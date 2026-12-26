package io.qihai.role.lasthope;

import io.wifi.starrailexpress.contract.combat.PlayerEliminationEvents;
import io.wifi.starrailexpress.api.WorldInteractionRules;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import org.agmas.noellesroles.component.DeathPenaltyComponent;
import org.agmas.noellesroles.component.ModComponents;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * 希望时刻：中途死亡玩家视野强制锁定在「最后的希望」身上（亡命徒难民时刻同款 DeathPenalty 镜头）。
 * 希望时刻开始前已旁观的玩家不施加锁定。
 * 被锁视角者无法看见玩家尸体（服务端不追踪 + 客户端不渲染）。
 * 客户端统一皮肤由 {@link io.qihai.client.LastHopeAppearanceClient} 处理。
 */
public final class LastHopeSpectatorLockHandler {

    private LastHopeSpectatorLockHandler() {
    }

    public static void register() {
        PlayerEliminationEvents.CAN_REVIVE_IN_ROLE.register(player ->
                player instanceof ServerPlayer target && LastHopeCheckpoint.canRestore(target));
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
        WorldInteractionRules.registerHiddenMarker((entity, viewer) ->
                entity instanceof PlayerBodyEntity && isLockedToLastHope(viewer));
        EntityTrackingEvents.START_TRACKING.register((tracked, player) -> {
            if (tracked instanceof PlayerBodyEntity && isLockedToLastHope(player)) {
                player.connection.send(new ClientboundRemoveEntitiesPacket(tracked.getId()));
            }
        });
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
        hideBodiesFrom(victim);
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

    /** 立即从被锁玩家客户端移除已追踪的尸体实体。 */
    private static void hideBodiesFrom(ServerPlayer viewer) {
        if (!(viewer.level() instanceof ServerLevel level)) {
            return;
        }
        List<? extends PlayerBodyEntity> bodies = level.getEntities(
                EntityTypeTest.forClass(PlayerBodyEntity.class),
                body -> !body.isRemoved());
        if (bodies.isEmpty()) {
            return;
        }
        int[] ids = new int[bodies.size()];
        for (int i = 0; i < bodies.size(); i++) {
            ids[i] = bodies.get(i).getId();
        }
        viewer.connection.send(new ClientboundRemoveEntitiesPacket(ids));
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
