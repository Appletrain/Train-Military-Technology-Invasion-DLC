package io.qihai.client;

import io.qihai.role.lasthope.LastHopeRedemptionHandler;
import io.wifi.starrailexpress.client.StatusInit;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * 客户端「救赎时刻」状态条：与亡命徒时刻同一套 {@link StatusInit} / StatusBarHUD。
 */
@Environment(EnvType.CLIENT)
public final class LastHopeRedemptionClient {

    private static long endGameTime;
    /** 希望时刻起始 gameTime。 */
    private static long startGameTime;
    private static boolean registered;

    private LastHopeRedemptionClient() {
    }

    public static void register() {
        ensureStatusBar();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
    }

    public static void apply(long end) {
        if (end <= 0L) {
            clear();
            return;
        }
        if (endGameTime <= 0L || startGameTime <= 0L) {
            startGameTime = end - LastHopeRedemptionHandler.DURATION_TICKS;
        }
        endGameTime = end;
        // 语言可能晚于入口加载，每次同步时刷新名称
        String name = Component.translatable("hud.qihai.last_hope.redemption_moment").getString();
        StatusInit.statusBars.put(LastHopeRedemptionHandler.STATUS_BAR_ID,
                new StatusInit.StatusBar(
                        LastHopeRedemptionHandler.STATUS_BAR_ID,
                        name,
                        LastHopeRedemptionClient::progress));
        registered = true;
    }

    public static void clear() {
        endGameTime = 0L;
        startGameTime = 0L;
    }

    /** 希望时刻是否进行中（驱动状态条进度与亡命徒同款 BGM）。 */
    public static boolean isActive() {
        if (endGameTime <= 0L) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.level().getGameTime() < endGameTime;
    }

    private static void ensureStatusBar() {
        if (registered) {
            return;
        }
        registered = true;
        String name = Component.translatable("hud.qihai.last_hope.redemption_moment").getString();
        StatusInit.statusBars.put(LastHopeRedemptionHandler.STATUS_BAR_ID,
                new StatusInit.StatusBar(
                        LastHopeRedemptionHandler.STATUS_BAR_ID,
                        name,
                        LastHopeRedemptionClient::progress));
    }

    private static float progress() {
        if (endGameTime <= 0L || startGameTime <= 0L) {
            return 0f;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return 0f;
        }
        Level level = mc.player.level();
        long span = Math.max(1L, endGameTime - startGameTime);
        return Mth.clamp((level.getGameTime() - startGameTime) / (float) span, 0f, 1f);
    }
}
