package io.qihai.content.item;

import net.minecraft.server.level.ServerPlayer;

/**
 * 弹夹装填：手持右键开始，固定 {@link #REFILL_TICKS}（45 秒）后装至满弹（25 发）。
 * 群体超载生效时开始的压弹减少 15 秒，并在开始时锁定，技能结束后不会加回。
 */
public final class MagazineRefillHandler {

    /** 45 秒 = 900 tick */
    public static final int REFILL_TICKS = 900;

    private static final TimedMagazineRefillTracker TRACKER = new TimedMagazineRefillTracker(
            REFILL_TICKS,
            MagazineItem.MAX_AMMO,
            true,
            "item.qihai.magazine",
            MagazineItem::isMagazine,
            MagazineItem::getAmmoRemaining);

    private MagazineRefillHandler() {
    }

    public static void register() {
        TRACKER.register();
    }

    public static boolean isRefilling(ServerPlayer player) {
        return TRACKER.isRefilling(player);
    }

    public static int getRefillTicks(ServerPlayer player) {
        return TRACKER.getRefillTicks(player);
    }

    public static void reduceRemaining(ServerPlayer player, int ticks) {
        TRACKER.reduceRemaining(player, ticks);
    }

    public static boolean tryStart(ServerPlayer player) {
        return TRACKER.tryStart(player);
    }

    public static void cancel(ServerPlayer player, boolean message) {
        TRACKER.cancel(player, message);
    }
}
