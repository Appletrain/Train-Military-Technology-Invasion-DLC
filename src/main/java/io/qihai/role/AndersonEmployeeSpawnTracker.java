package io.qihai.role;

import net.minecraft.world.phys.Vec3;

/**
 * 记录本局安德森员工开局出生点、猎鹰小队是否已被召唤，
 * 以及已激活潜伏机器人是否已因猎鹰召唤获得机械步枪（员工召唤 / 机器人自召共用一次）。
 */
public final class AndersonEmployeeSpawnTracker {

    private static boolean spawnCaptured;
    private static double spawnX;
    private static double spawnY;
    private static double spawnZ;
    private static boolean squadSummoned;
    /** 已激活潜伏机器人因猎鹰召唤获得 QH2+弹夹（本局仅一次）。 */
    private static boolean robotFalconRifleGranted;

    private AndersonEmployeeSpawnTracker() {
    }

    public static void clear() {
        spawnCaptured = false;
        spawnX = spawnY = spawnZ = 0;
        squadSummoned = false;
        robotFalconRifleGranted = false;
    }

    public static void captureSpawn(double x, double y, double z) {
        spawnX = x;
        spawnY = y;
        spawnZ = z;
        spawnCaptured = true;
    }

    public static boolean hasSpawnPoint() {
        return spawnCaptured;
    }

    public static boolean isNearSpawn(Vec3 pos, double range) {
        if (!spawnCaptured || pos == null) {
            return false;
        }
        return pos.distanceToSqr(new Vec3(spawnX, spawnY, spawnZ)) <= range * range;
    }

    public static boolean isSquadSummoned() {
        return squadSummoned;
    }

    public static void setSquadSummoned(boolean summoned) {
        squadSummoned = summoned;
    }

    public static boolean isRobotFalconRifleGranted() {
        return robotFalconRifleGranted;
    }

    public static void setRobotFalconRifleGranted(boolean granted) {
        robotFalconRifleGranted = granted;
    }
}
