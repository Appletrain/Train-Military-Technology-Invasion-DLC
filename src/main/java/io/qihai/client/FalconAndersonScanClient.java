package io.qihai.client;

import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.event.client.CommonInstinctEvents;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 猎鹰非生命扫描：高亮窗口内对安德森员工 / 已激活潜伏机器人为灰色轮廓。
 * <p>
 * 未激活潜伏机器人客户端职业为伪装身份，不会匹配机器人职业，故不会被高亮。
 */
public final class FalconAndersonScanClient {

    /** 灰色高亮 ARGB。 */
    public static final int GRAY_HIGHLIGHT = 0xFF9E9E9E;

    private static long highlightEndGameTime;

    private FalconAndersonScanClient() {
    }

    public static void register() {
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register(FalconAndersonScanClient::highlight);
        CommonInstinctEvents.SPECTATOR_COMMON_EVENT.register(FalconAndersonScanClient::highlight);
    }

    public static void setHighlightEndGameTime(long endGameTime) {
        highlightEndGameTime = endGameTime;
    }

    public static void clear() {
        highlightEndGameTime = 0L;
    }

    public static boolean isHighlightActive() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || highlightEndGameTime <= 0L) {
            return false;
        }
        return client.level.getGameTime() < highlightEndGameTime;
    }

    private static TrueFalseAndCustomResult<Integer> highlight(
            LocalPlayer self, net.minecraft.world.entity.Entity target, boolean hasInstinct) {
        if (!isHighlightActive()) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!(target instanceof Player other) || other == self) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!GameUtils.isPlayerAliveAndSurvival(other)) {
            return TrueFalseAndCustomResult.pass();
        }
        if (SREClient.gameComponent == null) {
            return TrueFalseAndCustomResult.pass();
        }
        if (SREClient.gameComponent.isRole(other, QihaiRoles.ANDERSON_EMPLOYEE)
                || SREClient.gameComponent.isRole(other, QihaiRoles.ANDERSON_LURKING_DISGUISE_ROBOT)) {
            return TrueFalseAndCustomResult.custom(GRAY_HIGHLIGHT);
        }
        return TrueFalseAndCustomResult.pass();
    }
}
