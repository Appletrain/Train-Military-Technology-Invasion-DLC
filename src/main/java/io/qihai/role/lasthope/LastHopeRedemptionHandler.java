package io.qihai.role.lasthope;

import io.wifi.starrailexpress.contract.combat.PlayerEliminationEvents;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import com.habitrain.core.api.EffectOwnershipApi;
import io.qihai.QihaiMod;
import io.qihai.modifier.LastHopeQuestionDeathHandler;
import io.qihai.network.LastHopeDiedS2CPayload;
import io.qihai.network.LastHopeRedemptionS2CPayload;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnDeathWithBody;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.network.PacketTracker;
import io.wifi.starrailexpress.network.RemoveStatusBarPayload;
import io.wifi.starrailexpress.network.TriggerStatusBarPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.agmas.noellesroles.init.ModEffects;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「最后的希望」复活后的救赎时刻：150 秒条状计时（亡命徒时刻同款）。
 * 期间沉默除「最后的希望」外全体玩家技能（{@link ModEffects#SKILL_BANED}）。
 * 到期或中途死亡：全体回溯至复活前检查点（「最后的希望」本人不回溯）；
 * 回溯时全体玩家黑屏 3 秒。
 */
public final class LastHopeRedemptionHandler {

    public static final String STATUS_BAR_ID = "redemption_moment";
    public static final String SILENCE_EFFECT_OWNER = "qihai:redemption_silence";
    public static final int DURATION_TICKS = 150 * 20;
    /** 回溯时全体黑屏时长（tick）。 */
    public static final int REWIND_BLACKOUT_TICKS = 3 * 20;
    /** 技能沉默效果刷新时长：持续施加，时刻结束后自然耗尽或主动清除。 */
    private static final int SKILL_BAN_REFRESH_TICKS = 40;

    private static final Map<UUID, Long> PENDING_END = new ConcurrentHashMap<>();

    private LastHopeRedemptionHandler() {
    }

    public static void register() {
        LastHopeSpectatorLockHandler.register();
        LastHopeBodyCleanup.register();
        ServerTickEvents.END_SERVER_TICK.register(LastHopeRedemptionHandler::tick);
        // 「最后的希望」本人死亡后不保留尸体（走公开 role-api 事件，替代未导出的 SRERole#onDeathWithBody）
        OnDeathWithBody.EVENT.register((victim, killer, deathReason, body) -> {
            if (victim == null || body == null || body.isRemoved()) {
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.getNullable(victim.level());
            if (game != null && LastHopeSkillImmunityHandler.isLastHopeRole(game.getRole(victim))) {
                body.discard();
            }
        });
        // 挂在 AFTER_KILL（晚于 GameMode.killPlayer 的赏金与死亡掉枪）确保死亡掉落物也被回溯清场
        PlayerEliminationEvents.AFTER_KILL.register(kill -> {
            if (kill != null && kill.victim() instanceof ServerPlayer sp) {
                LastHopeBodyCleanup.clearIfLastHope(sp);
                cancel(sp.getUUID(), sp.getServer());
            }
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                cancel(handler.player.getUUID(), server));
        OnGameEnd.EVENT.register((level, game) -> clearAll(level.getServer()));
    }

    /** 当前是否有进行中的救赎时刻。 */
    public static boolean isActive() {
        return !PENDING_END.isEmpty();
    }

    /** 指定玩家是否正处于救赎时刻（其为「最后的希望」）。 */
    public static boolean isActive(UUID uuid) {
        return uuid != null && PENDING_END.containsKey(uuid);
    }

    /** 当前希望时刻中存活的「最后的希望」（供旁观镜头锁定）。 */
    public static ServerPlayer findActiveLastHope(MinecraftServer server) {
        if (server == null || PENDING_END.isEmpty()) {
            return null;
        }
        for (UUID uuid : PENDING_END.keySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(uuid);
            if (PlayerParticipation.isActive(p)) {
                return p;
            }
        }
        return null;
    }

    /** 以「最后的希望」身份复活后启动救赎时刻。 */
    public static void start(ServerPlayer player) {
        if (player == null || player.getServer() == null) {
            return;
        }
        long end = player.level().getGameTime() + DURATION_TICKS;
        PENDING_END.put(player.getUUID(), end);
        syncAndTrigger(player.getServer(), end);
        silenceOtherSkills(player.getServer());
    }

    private static void tick(MinecraftServer server) {
        if (PENDING_END.isEmpty()) {
            return;
        }
        // 希望时刻持续沉默他人技能（含中途进服玩家）
        silenceOtherSkills(server);

        // 希望时刻内杀光所有其他玩家 → 独立胜利（不依赖阵营胜负检测）
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p != null && p.level() instanceof ServerLevel level
                    && LastHopeWinBlockHandler.tryClaimHopeMomentWin(level)) {
                return;
            }
        }

        Iterator<Map.Entry<UUID, Long>> it = PENDING_END.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            UUID uuid = entry.getKey();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null) {
                it.remove();
                LastHopeSpectatorLockHandler.clearLocks(server, uuid);
                java.util.Set<UUID> restored = LastHopeCheckpoint.restoreOthers(server, uuid);
                LastHopeShopPurchaseTracker.revertAfterHopeMoment(server, restored);
                applyRewindBlackout(server);
                LastHopeTaskRefresh.replaceWithFreshTaskForAll(server);
                if (PENDING_END.isEmpty()) {
                    clearSkillSilence(server);
                    clearBar(server);
                }
                continue;
            }
            if (!GameUtils.isGameRunning(player)) {
                clearAll(server);
                return;
            }

            long end = entry.getValue();
            boolean frozen = SREGameTimeComponent.KEY.get(player.level()).timeFrozen;
            if (frozen) {
                end += 1;
                entry.setValue(end);
                syncEnd(server, end);
                continue;
            }

            if (player.level().getGameTime() < end) {
                continue;
            }

            it.remove();
            LastHopeSpectatorLockHandler.clearLocks(server, uuid);
            if (PENDING_END.isEmpty()) {
                LastHopeEffectSuppressHandler.restoreAll(server);
                clearSkillSilence(server);
                clearBar(server);
            }
            LastHopeRoleData data = RoleData.getNullable(LastHopeRoleData.class, player);
            if (data != null) {
                data.stopGlowPulse();
            } else {
                player.setGlowingTag(false);
            }
            // 到期回溯：与中途死亡同款熄灭字幕
            broadcastDiedSubtitle(server);
            // 先处死「最后的希望」本人（触发并结束其死亡掉落），再统一回溯全体玩家与地面掉落物，避免死后掉枪残留
            GameUtils.killPlayer(player, true, null,
                    ResourceLocation.fromNamespaceAndPath(QihaiMod.MOD_ID, "redemption_moment"), true);
            LastHopeBodyCleanup.clearIfLastHope(player);
            java.util.Set<UUID> restored = LastHopeCheckpoint.restoreOthers(server, uuid);
            LastHopeShopPurchaseTracker.revertAfterHopeMoment(server, restored);
            applyRewindBlackout(server);
            LastHopeTaskRefresh.replaceWithFreshTaskForAll(server);
        }
    }

    /**
     * 希望时刻：对除「最后的希望」外的存活玩家施加技能禁用。
     */
    private static void silenceOtherSkills(MinecraftServer server) {
        if (server == null || PENDING_END.isEmpty()) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p == null || !PlayerParticipation.isActive(p)) {
                continue;
            }
            if (PENDING_END.containsKey(p.getUUID()) || LastHopeSkillImmunityHandler.isAliveLastHope(p)) {
                continue;
            }
            p.addEffect(new MobEffectInstance(
                    ModEffects.SKILL_BANED, SKILL_BAN_REFRESH_TICKS, 0, false, false, true));
            EffectOwnershipApi.claim(p, ModEffects.SKILL_BANED, SILENCE_EFFECT_OWNER);
        }
    }

    /** 希望时刻结束：清除因本时刻施加的技能沉默与全员盘丝。 */
    private static void clearSkillSilence(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p == null) {
                continue;
            }
            EffectOwnershipApi.releaseAndRemoveIfOwned(
                    p, MobEffects.WEAVING, LastHopeQuestionDeathHandler.WEAVING_EFFECT_OWNER);
            if (PENDING_END.containsKey(p.getUUID()) || LastHopeSkillImmunityHandler.isAliveLastHope(p)) {
                continue;
            }
            EffectOwnershipApi.releaseAndRemoveIfOwned(p, ModEffects.SKILL_BANED, SILENCE_EFFECT_OWNER);
        }
    }

    public static void cancel(UUID uuid, MinecraftServer server) {
        if (uuid == null || server == null) {
            return;
        }
        // 时刻到期路径已先 remove：此处 remove==null 则跳过，避免二次回溯
        if (PENDING_END.remove(uuid) == null) {
            return;
        }
        LastHopeSpectatorLockHandler.clearLocks(server, uuid);
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        // 中途死亡或断线：死亡字幕（与登场同色同字号）
        broadcastDiedSubtitle(server);
        // 中途死亡或断线：均触发全体与场地掉落物回溯（本人不回溯）
        java.util.Set<UUID> restored = LastHopeCheckpoint.restoreOthers(server, uuid);
        LastHopeShopPurchaseTracker.revertAfterHopeMoment(server, restored);
        if (player != null) {
            LastHopeRoleData data = RoleData.getNullable(LastHopeRoleData.class, player);
            if (data != null) {
                data.stopGlowPulse();
            } else {
                player.setGlowingTag(false);
            }
        }
        applyRewindBlackout(server);
        LastHopeTaskRefresh.replaceWithFreshTaskForAll(server);
        if (PENDING_END.isEmpty()) {
            LastHopeEffectSuppressHandler.restoreAll(server);
            clearSkillSilence(server);
            clearBar(server);
        }
    }

    /** 希望熄灭字幕：角色色 + 登场同款 HUD。 */
    private static void broadcastDiedSubtitle(MinecraftServer server) {
        if (server == null) {
            return;
        }
        LastHopeDiedS2CPayload died = new LastHopeDiedS2CPayload(LastHopeRole.COLOR);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PacketTracker.sendToClient(p, died);
        }
    }

    /** 回溯瞬间：全体玩家黑屏 3 秒（含旁观 / 已死）。 */
    private static void applyRewindBlackout(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p == null) {
                continue;
            }
            p.addEffect(new MobEffectInstance(
                    ModEffects.BLACK_MONITOR, REWIND_BLACKOUT_TICKS, 0, false, false, false));
        }
    }

    private static void syncAndTrigger(MinecraftServer server, long endGameTime) {
        syncEnd(server, endGameTime);
        TriggerStatusBarPayload trigger = new TriggerStatusBarPayload(STATUS_BAR_ID);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, trigger);
        }
    }

    private static void syncEnd(MinecraftServer server, long endGameTime) {
        UUID hopeId = primaryHopeId();
        LastHopeRedemptionS2CPayload payload = new LastHopeRedemptionS2CPayload(endGameTime, hopeId);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PacketTracker.sendToClient(p, payload);
        }
    }

    private static @Nullable UUID primaryHopeId() {
        if (PENDING_END.isEmpty()) {
            return null;
        }
        return PENDING_END.keySet().iterator().next();
    }

    private static void clearBar(MinecraftServer server) {
        LastHopeRedemptionS2CPayload clear = LastHopeRedemptionS2CPayload.clear();
        RemoveStatusBarPayload remove = new RemoveStatusBarPayload(STATUS_BAR_ID);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PacketTracker.sendToClient(p, clear);
            ServerPlayNetworking.send(p, remove);
        }
    }

    private static void clearAll(MinecraftServer server) {
        // 获胜/结束：关掉发光；先清旁观锁定（需 PENDING_END 尚在）
        if (server != null) {
            LastHopeSpectatorLockHandler.clearLocks(server, java.util.Set.copyOf(PENDING_END.keySet()));
            for (UUID uuid : PENDING_END.keySet()) {
                ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                if (p == null) {
                    continue;
                }
                LastHopeRoleData data = RoleData.getNullable(LastHopeRoleData.class, p);
                if (data != null) {
                    data.stopGlowPulse();
                } else {
                    p.setGlowingTag(false);
                }
            }
            // 获胜路径不走检查点回溯：对时刻内购买做完整回退
            LastHopeShopPurchaseTracker.revertAfterHopeMoment(server, java.util.Set.of());
        } else {
            LastHopeShopPurchaseTracker.clear();
        }
        PENDING_END.clear();
        LastHopeCheckpoint.clearAll();
        LastHopeEffectSuppressHandler.restoreAll(server);
        clearSkillSilence(server);
        if (server != null) {
            clearBar(server);
        }
    }

    public static void clearServerStop() {
        PENDING_END.clear();
        LastHopeCheckpoint.clearAll();
        LastHopeShopPurchaseTracker.clear();
        LastHopeEffectSuppressHandler.restoreAll(null);
    }
}
