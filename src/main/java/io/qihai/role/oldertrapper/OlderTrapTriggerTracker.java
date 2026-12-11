package io.qihai.role.oldertrapper;

import io.qihai.content.entity.OlderTrapEntity;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.minecraft.server.level.ServerLevel;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本局内每名玩家触发「更老的设陷者」陷阱的次数；对局结束/开局时一并清除场上陷阱。
 * <p>
 * 第 1 次：5 秒；第 2 次：10 秒；第 3 次及以后：15 秒。
 */
public final class OlderTrapTriggerTracker {

    public static final int DURATION_FIRST_TICKS = 5 * 20;
    public static final int DURATION_SECOND_TICKS = 10 * 20;
    public static final int DURATION_THIRD_PLUS_TICKS = 15 * 20;

    private static final Map<UUID, Integer> COUNTS = new ConcurrentHashMap<>();

    private OlderTrapTriggerTracker() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(OlderTrapTriggerTracker::clearRound);
        OnGameEnd.EVENT.register((level, game) -> clearRound(level));
    }

    public static void clear() {
        COUNTS.clear();
    }

    /** 清空触发计数，并移除该维度全部陷阱实体。 */
    public static void clearRound(ServerLevel level) {
        clear();
        OlderTrapEntity.clearAllInLevel(level);
    }

    /**
     * 记录一次触发并返回应施加的禁锢时长（tick）。
     *
     * @return 本次禁锢时长
     */
    public static int recordAndGetDurationTicks(UUID victimId) {
        if (victimId == null) {
            return DURATION_FIRST_TICKS;
        }
        int next = COUNTS.merge(victimId, 1, Integer::sum);
        return durationForCount(next);
    }

    public static int durationForCount(int triggerCount) {
        if (triggerCount <= 1) {
            return DURATION_FIRST_TICKS;
        }
        if (triggerCount == 2) {
            return DURATION_SECOND_TICKS;
        }
        return DURATION_THIRD_PLUS_TICKS;
    }

    public static int getCount(UUID victimId) {
        return victimId == null ? 0 : COUNTS.getOrDefault(victimId, 0);
    }

    public static void restoreCount(UUID victimId, int count) {
        if (victimId == null) {
            return;
        }
        if (count <= 0) {
            COUNTS.remove(victimId);
        } else {
            COUNTS.put(victimId, count);
        }
    }
}
