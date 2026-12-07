package io.qihai.client;

import io.qihai.content.combat.WeaponHealth;
import io.wifi.starrailexpress.event.client.OnRenderRoleName;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * 在玩家名字下方绘制武器血条（满血 {@link WeaponHealth#MAX}）。
 * 仅当血量未满时显示；脱战 30 秒后每秒回 1 点，回满后隐藏。
 */
@Environment(EnvType.CLIENT)
public final class WeaponHealthBarRenderer {

    private static final int BAR_WIDTH = 60;

    private WeaponHealthBarRenderer() {
    }

    public static void register() {
        OnRenderRoleName.RENDER_PLAYER_EXTRA.register((self, target, context, tickCounter, renderer) -> {
            if (target == null) {
                return;
            }
            Integer current = WeaponHealthClient.getVisibleHealth(target.getUUID());
            if (current == null) {
                return;
            }
            int max = WeaponHealth.MAX;
            float ratio = Mth.clamp(current / (float) max, 0f, 1f);

            context.pose().translate(0, 20, 0);
            int y = 0;
            int half = BAR_WIDTH / 2;
            context.fill(-half - 1, y - 1, half + 1, y + 4, 0xAA000000);
            context.fill(-half, y, -half + (int) (BAR_WIDTH * ratio), y + 3, 0xFFD32F2F);
            Component text = Component.literal(current + " / " + max);
            context.drawString(renderer, text, -renderer.width(text) / 2, y + 6, 0xFFFF6B6B);
            context.pose().translate(0, 16, 0);
        });
    }
}
