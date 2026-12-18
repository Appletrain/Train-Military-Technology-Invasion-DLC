package io.qihai.role.falcon;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.network.FalconAndersonScanS2CPayload;
import io.qihai.register.QihaiRoles;
import io.qihai.role.AndersonLurkingDisguiseTracker;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import io.wifi.starrailexpress.contract.match.RoundTime;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.game.ServerTaskInfoClasses;
import io.wifi.starrailexpress.network.PacketTracker;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.commands.BroadcastCommand;

/**
 * 猎鹰召唤提示结束后的「非生命与非法入侵者」扫描：
 * <ol>
 *   <li>提示结束后再等 15 秒</li>
 *   <li>全场提示「扫描准备就绪」</li>
 *   <li>5 秒准备</li>
 *   <li>安德森员工与已激活潜伏机器人灰色高亮 5 秒</li>
 *   <li>循环直至员工与所有已激活潜伏机器人均已阵亡</li>
 * </ol>
 */
public final class FalconAndersonScan {

    public static final int POST_ANNOUNCE_DELAY_TICKS = RoundTime.ticks(0, 15);
    public static final int COUNTDOWN_SECONDS = 5;
    public static final int HIGHLIGHT_TICKS = RoundTime.ticks(0, 5);
    /** 一轮高亮结束后，再进入下一轮准备提示的间隔。 */
    public static final int CYCLE_GAP_TICKS = RoundTime.ticks(0, 15);

    private static int generation;
    private static long highlightEndGameTime;

    private FalconAndersonScan() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(FalconAndersonScan::clearAndSync);
        OnGameEnd.EVENT.register((level, game) -> clearAndSync(level));
    }

    public static void clearAndSync(ServerLevel level) {
        generation++;
        highlightEndGameTime = 0L;
        syncHighlight(level, 0L);
    }

    public static void clearRaw() {
        generation++;
        highlightEndGameTime = 0L;
    }

    /** 召唤登场提示全部播完后调用：延迟后开始扫描循环。 */
    public static void scheduleAfterAnnounce(ServerLevel level) {
        if (level == null) {
            return;
        }
        int gen = ++generation;
        highlightEndGameTime = 0L;
        syncHighlight(level, 0L);
        GameUtils.serverAsynTaskLists.add(new ServerTaskInfoClasses.SchedulerTask(
                POST_ANNOUNCE_DELAY_TICKS,
                () -> {
                    if (gen != generation || !GameUtils.isGameRunning(level)) {
                        return;
                    }
                    beginReadyPhase(level, gen);
                }));
    }

    private static void beginReadyPhase(ServerLevel level, int gen) {
        if (gen != generation || !GameUtils.isGameRunning(level)) {
            return;
        }
        if (!hasScanTargets(level)) {
            clearAndSync(level);
            return;
        }

        Component ready = Component.translatable("message.qihai.falcon_squad.scan.ready")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD);
        for (ServerPlayer p : level.players()) {
            BroadcastCommand.BroadcastMessage(p, ready);
        }

        scheduleCountdown(level, gen, COUNTDOWN_SECONDS);
    }

    private static void scheduleCountdown(ServerLevel level, int gen, int secondsLeft) {
        if (secondsLeft <= 0) {
            beginHighlight(level, gen);
            return;
        }
        GameUtils.serverAsynTaskLists.add(new ServerTaskInfoClasses.SchedulerTask(20, () -> {
            if (gen != generation || !GameUtils.isGameRunning(level)) {
                return;
            }
            if (!hasScanTargets(level)) {
                clearAndSync(level);
                return;
            }
            scheduleCountdown(level, gen, secondsLeft - 1);
        }));
    }

    private static void beginHighlight(ServerLevel level, int gen) {
        if (gen != generation || !GameUtils.isGameRunning(level)) {
            return;
        }
        if (!hasScanTargets(level)) {
            clearAndSync(level);
            return;
        }

        highlightEndGameTime = level.getGameTime() + HIGHLIGHT_TICKS;
        syncHighlight(level, highlightEndGameTime);

        int wait = HIGHLIGHT_TICKS + CYCLE_GAP_TICKS;
        GameUtils.serverAsynTaskLists.add(new ServerTaskInfoClasses.SchedulerTask(wait, () -> {
            if (gen != generation || !GameUtils.isGameRunning(level)) {
                return;
            }
            if (!hasScanTargets(level)) {
                clearAndSync(level);
                return;
            }
            beginReadyPhase(level, gen);
        }));
    }

    /** 员工或任一已激活潜伏机器人仍存活时继续扫描。 */
    public static boolean hasScanTargets(ServerLevel level) {
        if (level == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return false;
        }
        for (ServerPlayer p : level.players()) {
            if (!PlayerParticipation.isActive(p)) {
                continue;
            }
            if (isAndersonScanTarget(p, game)) {
                return true;
            }
        }
        return false;
    }

    /** 员工或已激活潜伏机器人（未激活机器人不算）。 */
    public static boolean isAndersonScanTarget(Player player, SREGameWorldComponent game) {
        if (player == null || game == null) {
            return false;
        }
        if (AndersonLurkingDisguiseTracker.isActivated(player)) {
            return true;
        }
        // 未激活潜伏机器人即使真实身份是机器人也不高亮
        if (AndersonLurkingDisguiseTracker.isLurkingRobot(player)
                && !AndersonLurkingDisguiseTracker.isActivated(player)) {
            return false;
        }
        return game.isRole(player, QihaiRoles.ANDERSON_EMPLOYEE);
    }

    private static void syncHighlight(ServerLevel level, long endGameTime) {
        if (level == null || level.getServer() == null) {
            return;
        }
        FalconAndersonScanS2CPayload packet = new FalconAndersonScanS2CPayload(endGameTime);
        for (ServerPlayer p : PlayerLookup.all(level.getServer())) {
            PacketTracker.sendToClient(p, packet);
        }
    }
}
