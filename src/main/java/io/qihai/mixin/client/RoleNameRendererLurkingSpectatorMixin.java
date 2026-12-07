package io.qihai.mixin.client;

import io.qihai.client.AndersonLurkingSpectatorHudClient;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.client.gui.RoleNameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 旁观看潜伏机器人时跳过默认职业行，改由三行自定义 HUD 显示。
 */
@Mixin(RoleNameRenderer.class)
public class RoleNameRendererLurkingSpectatorMixin {

    @Redirect(
            method = "renderHud",
            at = @At(
                    value = "INVOKE",
                    target = "Lio/wifi/starrailexpress/client/SREClient;isPlayerSpectatingOrCreative()Z"))
    private static boolean qihai$skipDefaultSpectatorRoleWhenLurking() {
        if (AndersonLurkingSpectatorHudClient.shouldSkipDefaultSpectatorRole()) {
            return false;
        }
        return SREClient.isPlayerSpectatingOrCreative();
    }
}
