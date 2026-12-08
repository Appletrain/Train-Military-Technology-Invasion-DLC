package io.qihai.client.screen;

import io.qihai.network.AdminPanelAdjustTimeC2SPayload;
import io.qihai.network.AdminPanelFreezeTimeC2SPayload;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

import static io.qihai.client.screen.AdminPanelRenderWidgets.*;

/**
 * In-match countdown & pause/resume control tab for {@link AdminPanelScreen}.
 */
final class AdminPanelInGameTab {

    private static final int[] TIME_DELTAS = {1, 5, 10, 100};

    private AdminPanelInGameTab() {
    }

    static boolean isMatchRunning(Minecraft mc) {
        return mc != null && GameUtils.isGameRunning(mc.level);
    }

    static void render(
            GuiGraphics g,
            Font font,
            Minecraft mc,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        if (!isMatchRunning(mc)) {
            drawFittedCentered(g, font,
                    Component.translatable("screen.qihai.admin_panel.in_game.not_in_game"),
                    contentX, contentY + contentH / 2 - 6, contentW, 12, MUTED, mouseX, mouseY, tooltipSink);
            return;
        }
        int cx = contentX + contentW / 2;
        g.drawCenteredString(font,
                Component.translatable("screen.qihai.admin_panel.in_game.time")
                        .withStyle(ChatFormatting.BOLD),
                cx, contentY + 8, TEXT);
        boolean paused = isMatchTimePaused(mc);
        Component clock = formatRemainingGameTime(mc);
        if (paused) {
            clock = clock.copy().append(Component.translatable("screen.qihai.admin_panel.in_game.time.paused")
                    .withStyle(ChatFormatting.RED));
        }
        g.drawCenteredString(font, clock, cx, contentY + 24, GOLD);

        int rowW = Math.min(360, contentW - 16);
        int rowX = contentX + (contentW - rowW) / 2;
        int plusY = contentY + 52;
        int minusY = plusY + INFO_BTN_H + 8;
        drawTimeDeltaRow(g, font, rowX, plusY, rowW, mouseX, mouseY, true);
        drawTimeDeltaRow(g, font, rowX, minusY, rowW, mouseX, mouseY, false);
        drawFreezeButton(g, font, rowX, minusY + INFO_BTN_H + 12, rowW, mouseX, mouseY, paused);
    }

    static boolean mouseClicked(
            Minecraft mc,
            double mouseX,
            double mouseY,
            int contentX,
            int contentY,
            int contentW,
            Runnable playClick) {
        if (!isMatchRunning(mc)) {
            return false;
        }
        int rowW = Math.min(360, contentW - 16);
        int rowX = contentX + (contentW - rowW) / 2;
        int plusY = contentY + 52;
        int minusY = plusY + INFO_BTN_H + 8;
        if (clickTimeDeltaRow(mouseX, mouseY, rowX, plusY, rowW, true, playClick)) {
            return true;
        }
        if (clickTimeDeltaRow(mouseX, mouseY, rowX, minusY, rowW, false, playClick)) {
            return true;
        }
        return clickFreezeButton(mc, mouseX, mouseY, rowX, minusY + INFO_BTN_H + 12, rowW, playClick);
    }

    private static boolean isMatchTimePaused(Minecraft mc) {
        if (mc == null || mc.level == null) {
            return false;
        }
        SREGameTimeComponent time = SREGameTimeComponent.KEY.get(mc.level);
        return time != null && time.timeFrozen;
    }

    private static Component formatRemainingGameTime(Minecraft mc) {
        if (mc == null || mc.level == null) {
            return Component.literal("--:--");
        }
        SREGameTimeComponent time = SREGameTimeComponent.KEY.get(mc.level);
        int ticks = time == null ? 0 : Math.max(0, time.getTime());
        int totalSec = ticks / 20;
        int min = totalSec / 60;
        int sec = totalSec % 60;
        return Component.literal(String.format("%d:%02d", min, sec));
    }

    private static void drawTimeDeltaRow(
            GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY, boolean add) {
        int gap = 6;
        int btnW = (w - gap * 3) / 4;
        for (int i = 0; i < TIME_DELTAS.length; i++) {
            int bx = x + i * (btnW + gap);
            boolean hover = mouseX >= bx && mouseX < bx + btnW
                    && mouseY >= y && mouseY < y + INFO_BTN_H;
            int bg = hover ? 0xAA5A4020 : 0x88503018;
            g.fill(bx, y, bx + btnW, y + INFO_BTN_H, bg);
            g.renderOutline(bx, y, btnW, INFO_BTN_H, hover ? GOLD : BORDER);
            String label = (add ? "+" : "-") + TIME_DELTAS[i]
                    + Component.translatable("screen.qihai.admin_panel.in_game.time.unit").getString();
            g.drawCenteredString(font, label, bx + btnW / 2, y + 4, TEXT);
        }
    }

    private static void drawFreezeButton(
            GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY, boolean paused) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + APPLY_H;
        int bg = hover ? 0xAA5A4020 : 0x88503018;
        g.fill(x, y, x + w, y + APPLY_H, bg);
        g.renderOutline(x, y, w, APPLY_H, hover ? GOLD : BORDER);
        Component label = Component.translatable(paused
                ? "screen.qihai.admin_panel.in_game.time.resume"
                : "screen.qihai.admin_panel.in_game.time.pause");
        g.drawCenteredString(font, label, x + w / 2, y + 7, TEXT);
    }

    private static boolean clickFreezeButton(
            Minecraft mc, double mouseX, double mouseY, int x, int y, int w, Runnable playClick) {
        if (mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + APPLY_H) {
            ClientPlayNetworking.send(new AdminPanelFreezeTimeC2SPayload(!isMatchTimePaused(mc)));
            playClick.run();
            return true;
        }
        return false;
    }

    private static boolean clickTimeDeltaRow(
            double mouseX, double mouseY, int x, int y, int w, boolean add, Runnable playClick) {
        int gap = 6;
        int btnW = (w - gap * 3) / 4;
        for (int i = 0; i < TIME_DELTAS.length; i++) {
            int bx = x + i * (btnW + gap);
            if (mouseX >= bx && mouseX < bx + btnW && mouseY >= y && mouseY < y + INFO_BTN_H) {
                int delta = add ? TIME_DELTAS[i] : -TIME_DELTAS[i];
                ClientPlayNetworking.send(new AdminPanelAdjustTimeC2SPayload(delta));
                playClick.run();
                return true;
            }
        }
        return false;
    }
}
