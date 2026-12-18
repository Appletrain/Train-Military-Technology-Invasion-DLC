package io.qihai.content.combat;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.content.item.TrainingGroundZone;
import io.qihai.network.WeaponHealthSyncS2CPayload;
import io.qihai.role.AndersonLurkingActivationFeedback;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.event.OnPlayerDeath;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.network.PacketTracker;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 武器虚拟血条（服务端，全武器共用）。
 * <p>
 * 满血 {@link WeaponHealth#MAX}；命中扣血并重置脱战计时。
 * 扣到 0 时走正常击杀：护盾、免疫一次的道具或技能会先触发；
 * 若因此没有死亡，血条回到 {@link WeaponHealth#SHIELD_RESTORE}。
 * 脱战 {@link WeaponHealth#REGEN_DELAY_SECONDS} 秒后每秒回复
 * {@link WeaponHealth#REGEN_PER_SECOND} 点（懒计算，只在受伤时同步）。
 */
public final class WeaponHealthTracker {

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private record State(int baseHealth, long lastHurtGameTime) {
    }

    public record Snapshot(boolean present, int baseHealth, long lastHurtGameTime) {
    }

    private WeaponHealthTracker() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(level -> clearAll(level.getServer()));
        OnGameEnd.EVENT.register((level, game) -> clearAll(level.getServer()));
        OnPlayerDeath.EVENT.register((player, reason) -> {
            if (player instanceof ServerPlayer sp) {
                clearPlayer(sp);
            }
        });
    }

    /**
     * 武器命中结算（使用 {@link WeaponHealth#HIT_DAMAGE}）。
     *
     * @return true 若本次命中导致击杀
     */
    public static boolean applyHit(ServerPlayer shooter, ServerPlayer target, ResourceLocation deathReason) {
        return applyHit(shooter, target, deathReason, WeaponHealth.HIT_DAMAGE);
    }

    /**
     * 武器命中结算（自定义伤害）。
     *
     * @return true 若本次命中导致击杀
     */
    public static boolean applyHit(ServerPlayer shooter, ServerPlayer target,
                                   ResourceLocation deathReason, int damage) {
        if (!PlayerParticipation.isActive(target)) {
            return false;
        }
        if (!TrainingGroundZone.canAffect(shooter, target)) {
            return false;
        }
        if (AndersonLurkingActivationFeedback.blockWeaponHit(shooter, target)) {
            return false;
        }
        long gameTime = target.level().getGameTime();
        UUID id = target.getUUID();
        int current = getEffectiveHealth(id, gameTime);
        int hp = Math.max(0, current - Math.max(0, damage));
        if (hp > 0) {
            STATES.put(id, new State(hp, gameTime));
            sync(target, hp, gameTime);
            return false;
        }

        // 致命一击走正常击杀，让护盾与免疫一次的道具/技能先结算
        GameUtils.killPlayer(target, true, shooter, deathReason);
        if (PlayerParticipation.isActive(target)) {
            int restored = WeaponHealth.SHIELD_RESTORE;
            STATES.put(id, new State(restored, gameTime));
            sync(target, restored, gameTime);
            return false;
        }
        STATES.remove(id);
        syncClear(target);
        return true;
    }

    public static int getEffectiveHealth(UUID playerId, long gameTime) {
        State state = STATES.get(playerId);
        if (state == null) {
            return WeaponHealth.MAX;
        }
        return WeaponHealth.getEffectiveHealth(state.baseHealth(), state.lastHurtGameTime(), gameTime);
    }

    /** 清除该玩家的武器虚拟血条（训练场离开等）。 */
    public static void clearFor(ServerPlayer player) {
        clearPlayer(player);
    }

    public static Snapshot capture(UUID playerId) {
        if (playerId == null) {
            return new Snapshot(false, WeaponHealth.MAX, 0L);
        }
        State state = STATES.get(playerId);
        if (state == null) {
            return new Snapshot(false, WeaponHealth.MAX, 0L);
        }
        return new Snapshot(true, state.baseHealth(), state.lastHurtGameTime());
    }

    public static void restore(ServerPlayer player, @Nullable Snapshot snapshot) {
        if (player == null) {
            return;
        }
        if (snapshot == null || !snapshot.present()) {
            clearPlayer(player);
            return;
        }
        STATES.put(player.getUUID(), new State(snapshot.baseHealth(), snapshot.lastHurtGameTime()));
        sync(player, snapshot.baseHealth(), snapshot.lastHurtGameTime());
    }

    public static void clearRaw() {
        STATES.clear();
    }

    private static void clearPlayer(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (STATES.remove(player.getUUID()) != null) {
            syncClear(player);
        }
    }

    private static void clearAll(net.minecraft.server.MinecraftServer server) {
        if (server == null) {
            STATES.clear();
            return;
        }
        for (UUID id : STATES.keySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) {
                syncClear(p);
            }
        }
        STATES.clear();
    }

    private static void sync(ServerPlayer target, int baseHealth, long lastHurtGameTime) {
        WeaponHealthSyncS2CPayload packet =
                new WeaponHealthSyncS2CPayload(target.getUUID(), baseHealth, lastHurtGameTime);
        for (ServerPlayer p : PlayerLookup.all(target.server)) {
            PacketTracker.sendToClient(p, packet);
        }
    }

    private static void syncClear(ServerPlayer target) {
        WeaponHealthSyncS2CPayload packet =
                new WeaponHealthSyncS2CPayload(target.getUUID(), -1, 0L);
        for (ServerPlayer p : PlayerLookup.all(target.server)) {
            PacketTracker.sendToClient(p, packet);
        }
    }
}
