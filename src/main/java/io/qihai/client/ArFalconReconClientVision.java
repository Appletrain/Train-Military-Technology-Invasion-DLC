package io.qihai.client;

import net.minecraft.client.Minecraft;

/**
 * 客户端「高效骇入」结束时间（由 S2C 同步）。
 */
public final class ArFalconReconClientVision {

    private static long hackEndGameTime;

    private ArFalconReconClientVision() {
    }

    public static void setHackEndGameTime(long endGameTime) {
        hackEndGameTime = endGameTime;
    }

    public static void clear() {
        hackEndGameTime = 0;
    }

    public static boolean isHackActive() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || hackEndGameTime <= 0) {
            return false;
        }
        return mc.level.getGameTime() < hackEndGameTime;
    }
}
