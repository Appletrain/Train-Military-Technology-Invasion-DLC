package io.qihai.role.lasthope;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.event.OnDeathWithBody;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 「最后的希望」死亡后清除自身尸体。
 * <p>
 * 仅 {@link LastHopeRole#onDeathWithBody} 同 tick {@code discard} 在部分路径
 * （希望时刻回溯、客户端已追踪生成包等）不可靠，故叠加事件与延后兜底。
 */
public final class LastHopeBodyCleanup {

    private LastHopeBodyCleanup() {
    }

    public static void register() {
        OnDeathWithBody.EVENT.register((victim, killer, deathReason, body) -> {
            if (!shouldClear(victim, body)) {
                return;
            }
            discardBody(body);
            if (victim instanceof ServerPlayer sp) {
                scheduleClearOwnedBodies(sp);
            }
        });
    }

    /**
     * 若死者是「最后的希望」（或尸体已标记为该身份），清除其场上尸体。
     * 非该身份玩家调用时为空操作。
     */
    public static void clearIfLastHope(@Nullable ServerPlayer player) {
        if (player == null || !isLastHopeVictim(player)) {
            return;
        }
        clearOwnedBodies(player);
    }

    /** 立即清除该玩家场上所有匹配尸体（含延后一 tick 再扫一次）。 */
    public static void clearOwnedBodies(@Nullable ServerPlayer player) {
        if (player == null) {
            return;
        }
        discardOwnedBodiesNow(player);
        scheduleClearOwnedBodies(player);
    }

    public static boolean shouldClear(@Nullable Player victim, @Nullable PlayerBodyEntity body) {
        if (isLastHopeBody(body)) {
            return true;
        }
        return isLastHopeVictim(victim);
    }

    /** 不要求仍存活：死亡旁观后身份仍在时也应清尸。 */
    private static boolean isLastHopeVictim(@Nullable Player victim) {
        if (victim == null || QihaiRoles.LAST_HOPE == null) {
            return false;
        }
        if (LastHopeRedemptionHandler.isActive(victim.getUUID())) {
            return true;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.getNullable(victim.level());
        if (game == null) {
            return false;
        }
        return game.isRole(victim, QihaiRoles.LAST_HOPE);
    }

    private static boolean isLastHopeBody(@Nullable PlayerBodyEntity body) {
        if (body == null || QihaiRoles.LAST_HOPE_ID == null) {
            return false;
        }
        PlayerBodyEntityComponent comp = PlayerBodyEntityComponent.KEY.get(body);
        if (comp == null || comp.playerRole == null) {
            return false;
        }
        return QihaiRoles.LAST_HOPE_ID.equals(comp.playerRole);
    }

    private static void discardBody(@Nullable PlayerBodyEntity body) {
        if (body != null && !body.isRemoved()) {
            body.discard();
        }
    }

    private static void discardOwnedBodiesNow(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        UUID uuid = player.getUUID();
        List<? extends PlayerBodyEntity> bodies = level.getEntities(
                EntityTypeTest.forClass(PlayerBodyEntity.class),
                Entity::isAlive);
        List<PlayerBodyEntity> toRemove = new ArrayList<>();
        for (PlayerBodyEntity body : bodies) {
            if (body == null || body.isRemoved()) {
                continue;
            }
            if (uuid.equals(body.getPlayerUuid())) {
                toRemove.add(body);
            }
        }
        for (PlayerBodyEntity body : toRemove) {
            discardBody(body);
        }
    }

    private static void scheduleClearOwnedBodies(ServerPlayer player) {
        if (player.getServer() == null) {
            return;
        }
        UUID uuid = player.getUUID();
        player.getServer().execute(() -> {
            ServerPlayer online = player.getServer().getPlayerList().getPlayer(uuid);
            if (online != null) {
                discardOwnedBodiesNow(online);
            }
        });
    }
}