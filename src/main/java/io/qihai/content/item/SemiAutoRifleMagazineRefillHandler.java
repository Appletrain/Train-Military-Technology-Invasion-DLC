package io.qihai.content.item;

import net.minecraft.server.level.ServerPlayer;

/**
 * 射手步枪弹夹装填：手持右键开始，固定 {@link #REFILL_TICKS}（30 秒）后装至满弹（15 发）。
 * 群体超载生效时开始的压弹减少 15 秒，并在开始时锁定。
 */
public final class SemiAutoRifleMagazineRefillHandler {

    /** 30 秒 = 600 tick */
    public static final int REFILL_TICKS = 600;

    private static final TimedMagazineRefillTracker TRACKER = new TimedMagazineRefillTracker(
            REFILL_TICKS,
            SemiAutoRifleMagazineItem.MAX_AMMO,
            true,
            "item.qihai.semi_auto_rifle_magazine",
            SemiAutoRifleMagazineItem::isSemiAutoRifleMagazine,
            SemiAutoRifleMagazineItem::getAmmoRemaining);

    private SemiAutoRifleMagazineRefillHandler() {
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
