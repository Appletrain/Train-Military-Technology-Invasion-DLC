package io.qihai.role.falcon;

import io.qihai.role.AndersonEmployeeSpawnTracker;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;

/**
 * 猎鹰召唤多轮进度：
 * <ol>
 *   <li>第一轮：按工卡等级随机目标人数，从 G 响应者中复活；不足则保留差额</li>
 *   <li>第二轮：同样方式，只补差额</li>
 *   <li>第三轮：强制从死亡玩家中随机补满差额</li>
 * </ol>
 */
public final class FalconSummonProgress {

    /** 已完成轮次：0 未开始；1/2/3 已完成对应轮 */
    private static int wavesDone;
    /** 第一轮锁定的目标总人数 */
    private static int quota;
    /** 仍需补招人数 */
    private static int remaining;
    private static boolean pistolGranted;

    private FalconSummonProgress() {
    }

    public static void register() {
        OnGameStarted.EVENT.register(level -> clear());
        OnGameEnd.EVENT.register((level, game) -> clear());
    }

    public static void clear() {
        wavesDone = 0;
        quota = 0;
        remaining = 0;
        pistolGranted = false;
    }

    /** 是否已进行过至少一轮（用于旁观限制 / 发光等）。 */
    public static boolean hasStarted() {
        return wavesDone > 0 || AndersonEmployeeSpawnTracker.isSquadSummoned();
    }

    /** 差额已补满或已完成第三轮，不可再召唤。 */
    public static boolean isFullyComplete() {
        if (wavesDone >= 3) {
            return true;
        }
        return wavesDone > 0 && remaining <= 0;
    }

    public static boolean canStartNextWave() {
        return !isFullyComplete();
    }

    /** 即将进行的轮次：1 / 2 / 3 */
    public static int nextWave() {
        return wavesDone + 1;
    }

    public static int remaining() {
        return Math.max(0, remaining);
    }

    public static int quota() {
        return quota;
    }

    public static boolean isPistolGranted() {
        return pistolGranted;
    }

    public static void markPistolGranted() {
        pistolGranted = true;
    }

    /**
     * 记录一轮结果。
     *
     * @param waveQuota 本轮目标（第一轮为总配额；二/三轮为当时的 remaining）
     * @param assigned  本轮实际复活人数
     */
    public static void onWaveCompleted(int wave, int waveQuota, int assigned) {
        int got = Math.max(0, assigned);
        if (wave <= 1) {
            quota = Math.max(0, waveQuota);
            remaining = Math.max(0, quota - got);
            wavesDone = 1;
            AndersonEmployeeSpawnTracker.setSquadSummoned(true);
        } else if (wave == 2) {
            remaining = Math.max(0, remaining - got);
            wavesDone = 2;
        } else {
            remaining = Math.max(0, remaining - got);
            wavesDone = 3;
            remaining = 0;
        }
        if (remaining <= 0 && wavesDone > 0) {
            remaining = 0;
        }
    }
}
