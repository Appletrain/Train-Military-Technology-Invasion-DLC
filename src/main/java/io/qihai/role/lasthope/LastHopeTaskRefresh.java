package io.qihai.role.lasthope;

import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.scene.SceneTaskManager;
import org.jetbrains.annotations.Nullable;

/**
 * 希望时刻结束后：清空旧任务，仅发放并保留一个新任务。
 */
public final class LastHopeTaskRefresh {

    private LastHopeTaskRefresh() {
    }

    /** 对局内存活玩家：丢弃现有任务，随机发一个新任务。 */
    public static void replaceWithFreshTaskForAll(@Nullable MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player == null || !GameUtils.isGameRunning(player)) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvivalIgnoreShitSplit(player)) {
                continue;
            }
            replaceWithFreshTask(player);
        }
    }

    private static void replaceWithFreshTask(ServerPlayer player) {
        SREPlayerTaskComponent tasks = SREPlayerTaskComponent.KEY.get(player);
        if (tasks == null) {
            return;
        }
        tasks.tasks.clear();
        tasks.parallelTaskTypes.clear();
        tasks.parallelTaskGenerated = false;
        tasks.currentTaskAge = 0;
        SceneTaskManager.clear(player);

        SREPlayerTaskComponent.TrainTask task = tasks.generateTask();
        if (task != null) {
            tasks.tasks.put(task.getType(), task);
            tasks.timesGotten.putIfAbsent(task.getType(), 1);
            tasks.timesGotten.put(task.getType(), tasks.timesGotten.get(task.getType()) + 1);
            SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(player);
            tasks.moodWhenTaskAssigned = mood != null ? mood.getMood() : 1f;
        }

        SREGameTimeComponent gameTime = SREGameTimeComponent.KEY.get(player.level());
        long elapsed = 0L;
        if (gameTime != null) {
            elapsed = Math.max(0L, gameTime.getResetTime() - gameTime.getTime());
        }
        int minCooldown = GameConstants.getDynamicMinTaskCooldown(elapsed);
        int maxCooldown = GameConstants.getDynamicMaxTaskCooldown(elapsed);
        tasks.nextTaskTimer = Math.max(2, (int) (player.getRandom().nextFloat()
                * (maxCooldown - minCooldown) + minCooldown));
        tasks.refreshStartTick = -1;
        tasks.sync();
    }
}
