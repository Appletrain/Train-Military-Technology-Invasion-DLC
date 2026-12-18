package io.qihai.client;

import io.qihai.register.QihaiRoles;
import io.qihai.role.AndersonEmployeeRoleData;
import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 安德森员工 HUD：左下角显示附近扫描倒计时。
 */
public final class AndersonEmployeeHud {

    /** 功能蓝（计时），见 docs/ui_style.md */
    private static final int COLOR_TIMER = 0x5EB7D8;
    private static final int COLOR_READY = 0x72C17B;

    private AndersonEmployeeHud() {
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(QihaiRoles.ANDERSON_EMPLOYEE_ID, (graphics, deltaTracker) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.level == null) {
                return;
            }
            if (!PlayerParticipation.isActive(client.player)) {
                return;
            }

            AndersonEmployeeRoleData data =
                    RoleData.getNullable(AndersonEmployeeRoleData.class, client.player);
            if (data == null) {
                return;
            }

            int remainingTicks = data.getProximityScanCooldownTicks();
            int seconds = (remainingTicks + 19) / 20;
            Component text = remainingTicks <= 0
                    ? Component.translatable("hud.qihai.anderson.scan_ready")
                    : Component.translatable("hud.qihai.anderson.scan_countdown", seconds);
            int color = remainingTicks <= 0 ? COLOR_READY : COLOR_TIMER;

            int x = 10;
            int y = graphics.guiHeight() - 50;
            graphics.drawString(client.font, text, x, y, color);
        });
    }
}
