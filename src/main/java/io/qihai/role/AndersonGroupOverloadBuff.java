package io.qihai.role;

import io.wifi.starrailexpress.game.GameConstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「群体超载」增益：受影响玩家在持续时间内换弹加快 5 秒，弹夹压弹减少 15 秒。
 * 用结束游戏时间标记，避免每 tick 同步。
 */
public final class AndersonGroupOverloadBuff {

    public static final int DURATION_TICKS = GameConstants.getInTicks(0, 20);
    /** 换弹时间减少 5 秒 */
    public static final int RELOAD_SPEEDUP_TICKS = GameConstants.getInTicks(0, 5);
    /** 弹夹压弹减少 15 秒。开始时锁定，技能结束前已开始的压弹不会恢复这 15 秒。 */
    public static final int MAGAZINE_REFILL_SPEEDUP_TICKS = GameConstants.getInTicks(0, 15);

    /** playerUUID → buff 结束的 gameTime */
    private static final Map<UUID, Long> BUFF_END = new ConcurrentHashMap<>();

    private AndersonGroupOverloadBuff() {
    }

    public static void register() {
        // 开局/结束清除由 {@link AndersonFactionStatusCleanup} 统一处理
    }

    public static void clearAll() {
        BUFF_END.clear();
    }

    public static void apply(ServerPlayer player, long endGameTime) {
        BUFF_END.put(player.getUUID(), endGameTime);
    }

    public static boolean isActive(Player player) {
        if (player == null || player.level() == null) {
            return false;
        }
        Long end = BUFF_END.get(player.getUUID());
        if (end == null) {
            return false;
        }
        if (player.level().getGameTime() >= end) {
            BUFF_END.remove(player.getUUID());
            return false;
        }
        return true;
    }

    /** 清理已过期条目（可选，激活时顺带调用）。 */
    public static void purgeExpired(long gameTime) {
        Iterator<Map.Entry<UUID, Long>> it = BUFF_END.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue() <= gameTime) {
                it.remove();
            }
        }
    }
}
