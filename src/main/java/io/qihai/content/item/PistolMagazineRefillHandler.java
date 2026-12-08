package io.qihai.content.item;

import net.minecraft.server.level.ServerPlayer;

/**
 * 手枪弹夹装填：手持右键开始，固定 {@link #REFILL_TICKS}（15 秒）后装至满弹（7 发）。
 */
public final class PistolMagazineRefillHandler {

    /** 15 秒 = 300 tick */
    public static final int REFILL_TICKS = 300;

    private static final TimedMagazineRefillTracker TRACKER = new TimedMagazineRefillTracker(
            REFILL_TICKS,
            PistolMagazineItem.MAX_AMMO,
            false,
            "item.qihai.pistol_magazine",
            PistolMagazineItem::isPistolMagazine,
            PistolMagazineItem::getAmmoRemaining);

    private PistolMagazineRefillHandler() {
    }

    public static void register() {
        TRACKER.register();
    }

    public static boolean isRefilling(ServerPlayer player) {
        return TRACKER.isRefilling(player);
    }

    public static boolean tryStart(ServerPlayer player) {
        return TRACKER.tryStart(player);
    }

    public static void cancel(ServerPlayer player, boolean message) {
        TRACKER.cancel(player, message);
    }
}
