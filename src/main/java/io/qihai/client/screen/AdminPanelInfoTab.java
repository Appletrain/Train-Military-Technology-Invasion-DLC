package io.qihai.client.screen;

import io.qihai.client.admin.AdminPanelInfoClient;
import io.qihai.network.AdminPanelInfoAdjustC2SPayload;
import io.qihai.network.AdminPanelInfoRefreshC2SPayload;
import io.qihai.network.AdminPanelInfoSyncS2CPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.function.Consumer;

import static io.qihai.client.screen.AdminPanelRenderWidgets.*;

/**
 * Player live-inspection tab (inventory, action log, coins & sanity adjustments)
 * for {@link AdminPanelScreen}.
 */
final class AdminPanelInfoTab {

    private int playerScroll;
    private int playerMaxScroll;
    private int actionScroll;
    private int actionMaxScroll;
    private long lastRefreshGameTime = -1L;

    static int leftW(int contentW) {
        if (contentW >= 420) {
            return Math.max(110, (int) (contentW * 0.22F));
        }
        return Math.max(64, (int) (contentW * 0.23F));
    }

    void resetScroll() {
        playerScroll = 0;
        actionScroll = 0;
    }

    void resetPlayerScroll() {
        playerScroll = 0;
    }

    void updatePlayerScrollBounds(int visibleCount, int contentH) {
        int infoH = playerListHeight(contentH);
        playerMaxScroll = Math.max(0, visibleCount * ROW_H - infoH);
        playerScroll = Mth.clamp(playerScroll, 0, playerMaxScroll);
    }

    void onTabSelected(Minecraft mc, String selectedPlayerName) {
        lastRefreshGameTime = -1L;
        if (selectedPlayerName != null) {
            requestRefresh(mc, selectedPlayerName);
        }
    }

    void tick(Minecraft mc, long gt, String selectedPlayerName) {
        if (selectedPlayerName != null && (lastRefreshGameTime < 0 || gt - lastRefreshGameTime >= 40L)) {
            requestRefresh(mc, selectedPlayerName);
        }
    }

    void requestRefresh(Minecraft mc, String selectedPlayerName) {
        if (selectedPlayerName == null || selectedPlayerName.isBlank()) {
            return;
        }
        ClientPlayNetworking.send(new AdminPanelInfoRefreshC2SPayload(selectedPlayerName));
        if (mc != null && mc.level != null) {
            lastRefreshGameTime = mc.level.getGameTime();
        }
    }

    void render(
            GuiGraphics g,
            Font font,
            List<PlayerRow> allRows,
            List<PlayerRow> visibleRows,
            String selectedPlayerName,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        int leftW = leftW(contentW);
        int midX = midX(contentX, contentW);
        int midW = midW(contentW);
        int rightX = rightX(contentX, contentW);
        int rightW = rightW(contentW);
        int playerTop = playerListTop(contentY);
        int playerH = playerListHeight(contentH);

        playerMaxScroll = Math.max(0, visibleRows.size() * ROW_H - playerH);
        playerScroll = Mth.clamp(playerScroll, 0, playerMaxScroll);

        g.enableScissor(contentX, playerTop, contentX + leftW, playerTop + playerH);
        int y = playerTop - playerScroll;
        for (int i = 0; i < visibleRows.size(); i++) {
            PlayerRow row = visibleRows.get(i);
            int rowY = y + i * ROW_H;
            if (rowY + ROW_H < playerTop || rowY > playerTop + playerH) {
                continue;
            }
            boolean selected = row.name().equals(selectedPlayerName);
            boolean hover = mouseX >= contentX && mouseX < contentX + leftW
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= playerTop && mouseY < playerTop + playerH;
            int bg = selected ? 0x554A3820 : (hover ? 0x33FFFFFF : 0x151A1008);
            g.fill(contentX, rowY, contentX + leftW, rowY + ROW_H - 4, bg);
            if (selected) {
                g.fill(contentX, rowY, contentX + 2, rowY + ROW_H - 4, GOLD);
            }
            int faceSize = leftW < 95 ? 16 : FACE;
            int faceX = contentX + 4;
            int faceY = rowY + (ROW_H - 4 - faceSize) / 2;
            PlayerFaceRenderer.draw(g, row.skin(), faceX, faceY, faceSize);
            int nameX = faceX + faceSize + 5;
            int rowTextMaxW = Math.max(12, contentX + leftW - SCROLL_W - 4 - nameX);
            drawFittedLeft(g, font, Component.literal(row.name()), nameX, rowY + 6, rowTextMaxW, TEXT, false,
                    mouseX, mouseY, 10, tooltipSink);
            drawCurrentRoleLabel(g, font, row.name(), nameX, rowY + 18, rowTextMaxW, mouseX, mouseY, tooltipSink);
        }
        g.disableScissor();
        renderScrollbar(g, contentX + leftW - SCROLL_W - 1, playerTop, playerH, playerScroll, playerMaxScroll);
        if (!allRows.isEmpty() && visibleRows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.roles.player_search.empty"),
                    contentX + leftW / 2, playerTop + playerH / 2, MUTED);
        }

        if (allRows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.empty"),
                    contentX + contentW / 2, contentY + contentH / 2, MUTED);
            return;
        }

        if (selectedPlayerName == null) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.info.select_player"),
                    midX + midW / 2, contentY + contentH / 2, MUTED);
            return;
        }

        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.inventory"),
                midX, contentY, MUTED, false);
        renderInventory(g, font, selectedPlayerName, midX, contentY + 12, midW, contentH, mouseX, mouseY, tooltipSink);

        int actionTop = actionTop(contentY, contentH);
        int actionH = actionH(contentH);
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.actions"),
                midX, actionTop, MUTED, false);
        int listTop = actionTop + 12;
        int listH = Math.max(1, actionH - 12);
        List<String> actions = AdminPanelInfoClient.matches(selectedPlayerName)
                ? AdminPanelInfoClient.actions() : List.of();
        actionMaxScroll = Math.max(0, actions.size() * INFO_ACTION_ROW - listH);
        actionScroll = Mth.clamp(actionScroll, 0, actionMaxScroll);
        g.fill(midX, listTop, midX + midW, listTop + listH, 0x22000000);
        g.enableScissor(midX, listTop, midX + midW, listTop + listH);
        int ay = listTop - actionScroll;
        if (actions.isEmpty()) {
            g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.actions.empty"),
                    midX + 4, listTop + 4, MUTED, false);
        } else {
            for (int i = 0; i < actions.size(); i++) {
                int lineY = ay + i * INFO_ACTION_ROW;
                if (lineY + INFO_ACTION_ROW < listTop || lineY > listTop + listH) {
                    continue;
                }
                String line = actions.get(i);
                String clipped = font.plainSubstrByWidth(line, midW - 8);
                g.drawString(font, clipped, midX + 4, lineY + 1, TEXT, false);
            }
        }
        g.disableScissor();
        renderScrollbar(g, midX + midW - SCROLL_W, listTop, listH, actionScroll, actionMaxScroll);

        renderStats(g, font, selectedPlayerName, rightX, rightW, contentY, contentH, mouseX, mouseY, tooltipSink);
    }

    boolean mouseClicked(
            Minecraft mc,
            List<PlayerRow> visibleRows,
            String selectedPlayerName,
            Consumer<String> onSelectPlayer,
            double mouseX,
            double mouseY,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            Runnable playClick) {
        int leftW = leftW(contentW);
        int playerTop = playerListTop(contentY);
        int playerH = playerListHeight(contentH);
        int y = playerTop - playerScroll;
        for (int i = 0; i < visibleRows.size(); i++) {
            PlayerRow row = visibleRows.get(i);
            int rowY = y + i * ROW_H;
            if (mouseX >= contentX && mouseX < contentX + leftW
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= playerTop && mouseY < playerTop + playerH) {
                onSelectPlayer.accept(row.name());
                actionScroll = 0;
                lastRefreshGameTime = -1L;
                requestRefresh(mc, row.name());
                playClick.run();
                return true;
            }
        }

        if (selectedPlayerName == null) {
            return false;
        }
        boolean synced = AdminPanelInfoClient.matches(selectedPlayerName);
        boolean moodOk = synced && AdminPanelInfoClient.moodEditable();
        int rightX = rightX(contentX, contentW);
        int rightW = rightW(contentW);
        if (clickStatButtons(selectedPlayerName, mouseX, mouseY, rightX, coinsBtnY(contentY, rightW), rightW,
                true, true, playClick)) {
            return true;
        }
        return clickStatButtons(selectedPlayerName, mouseX, mouseY, rightX, sanityBtnY(contentY, rightW), rightW,
                false, moodOk, playClick);
    }

    boolean mouseScrolled(
            double mouseX,
            double mouseY,
            double scrollY,
            int contentX,
            int contentY,
            int contentW,
            int contentH) {
        int leftW = leftW(contentW);
        int playerTop = playerListTop(contentY);
        int playerH = playerListHeight(contentH);
        if (mouseX >= contentX && mouseX < contentX + leftW
                && mouseY >= playerTop && mouseY < playerTop + playerH && playerMaxScroll > 0) {
            playerScroll = Mth.clamp(playerScroll - (int) (scrollY * ROW_H), 0, playerMaxScroll);
            return true;
        }
        int midX = midX(contentX, contentW);
        int midW = midW(contentW);
        int listTop = actionTop(contentY, contentH) + 12;
        int listH = Math.max(1, actionH(contentH) - 12);
        if (mouseX >= midX && mouseX < midX + midW
                && mouseY >= listTop && mouseY < listTop + listH && actionMaxScroll > 0) {
            actionScroll = Mth.clamp(actionScroll - (int) (scrollY * INFO_ACTION_ROW), 0, actionMaxScroll);
            return true;
        }
        return false;
    }

    private static int rightW(int contentW) {
        if (contentW >= 420) {
            return Math.max(130, (int) (contentW * 0.26F));
        }
        return Math.max(76, (int) (contentW * 0.27F));
    }

    private static int midX(int contentX, int contentW) {
        return contentX + leftW(contentW) + GAP;
    }

    private static int midW(int contentW) {
        return Math.max(60, contentW - leftW(contentW) - rightW(contentW) - GAP * 2);
    }

    private static int rightX(int contentX, int contentW) {
        return midX(contentX, contentW) + midW(contentW) + GAP;
    }

    private static int playerListTop(int contentY) {
        return contentY + SEARCH_H + SEARCH_GAP;
    }

    private static int playerListHeight(int contentH) {
        return Math.max(1, contentH - SEARCH_H - SEARCH_GAP);
    }

    private static int invH(int contentH) {
        return Math.max(78, Math.min(120, (int) (contentH * 0.62F)));
    }

    private static int slotSize(int midW, int contentH) {
        int byW = Math.max(10, midW / 9);
        int byH = Math.max(10, (invH(contentH) - 12 - 14) / 5);
        return Math.min(INFO_SLOT, Math.min(byW, byH));
    }

    private static int actionTop(int contentY, int contentH) {
        return contentY + invH(contentH) + 4;
    }

    private static int actionH(int contentH) {
        return Math.max(24, contentH - invH(contentH) - 4);
    }

    private static boolean statsTwoRows(int w) {
        return w < 132;
    }

    private static int coinsBtnY(int contentY, int w) {
        return statsTwoRows(w) ? contentY + 42 : contentY + 60;
    }

    private static int sanityHeaderY(int contentY, int w) {
        return statsTwoRows(w) ? contentY + 78 : contentY + 104;
    }

    private static int sanityBtnY(int contentY, int w) {
        return statsTwoRows(w) ? contentY + 98 : contentY + 132;
    }

    private static void renderInventory(
            GuiGraphics g,
            Font font,
            String selectedPlayerName,
            int x,
            int y,
            int w,
            int contentH,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        List<AdminPanelInfoSyncS2CPayload.InvSlot> slots = AdminPanelInfoClient.matches(selectedPlayerName)
                ? AdminPanelInfoClient.inventory() : List.of();
        int slot = slotSize(w, contentH);
        int gridW = slot * 9;
        int startX = x + Math.max(0, (w - gridW) / 2);

        int armorY = y;
        String[] armorKeys = {
                "screen.qihai.admin_panel.info.slot.boots",
                "screen.qihai.admin_panel.info.slot.leggings",
                "screen.qihai.admin_panel.info.slot.chest",
                "screen.qihai.admin_panel.info.slot.helmet"
        };
        int labelGap = slot < 14 ? 9 : 12;
        for (int i = 0; i < 4; i++) {
            int sx = startX + i * slot;
            drawInvSlot(g, font, sx, armorY, slot, slotAt(slots, 36 + i), mouseX, mouseY, false, tooltipSink);
            drawFittedCentered(g, font, Component.translatable(armorKeys[i]),
                    sx, armorY + slot, slot, labelGap, 0xFF6A5A40, mouseX, mouseY, tooltipSink);
        }
        int offX = startX + 5 * slot;
        drawInvSlot(g, font, offX, armorY, slot, slotAt(slots, 40), mouseX, mouseY, false, tooltipSink);
        drawFittedCentered(g, font, Component.translatable("screen.qihai.admin_panel.info.slot.offhand"),
                offX, armorY + slot, slot, labelGap, 0xFF6A5A40, mouseX, mouseY, tooltipSink);

        int mainY = armorY + slot + labelGap;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int idx = 9 + row * 9 + col;
                drawInvSlot(g, font, startX + col * slot, mainY + row * slot, slot,
                        slotAt(slots, idx), mouseX, mouseY, false, tooltipSink);
            }
        }
        int hotY = mainY + 3 * slot + (slot < 14 ? 2 : 4);
        for (int col = 0; col < 9; col++) {
            drawInvSlot(g, font, startX + col * slot, hotY, slot,
                    slotAt(slots, col), mouseX, mouseY, false, tooltipSink);
        }
    }

    private static void renderStats(
            GuiGraphics g,
            Font font,
            String selectedPlayerName,
            int x,
            int w,
            int contentY,
            int contentH,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        boolean synced = AdminPanelInfoClient.matches(selectedPlayerName);
        int coins = synced ? AdminPanelInfoClient.coins() : 0;
        float sanity = synced ? AdminPanelInfoClient.sanity() : 1f;
        boolean moodOk = synced && AdminPanelInfoClient.moodEditable();
        boolean compact = statsTwoRows(w);

        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.role"),
                x, contentY, MUTED, false);
        drawCurrentRoleLabel(g, font, selectedPlayerName, x, contentY + 10, w, mouseX, mouseY, tooltipSink);

        int coinsY = compact ? contentY + 23 : contentY + 32;
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.coins"),
                x, coinsY, MUTED, false);
        g.drawString(font, Component.literal(String.valueOf(coins)).withStyle(ChatFormatting.GOLD),
                compact ? x + font.width(Component.translatable("screen.qihai.admin_panel.info.coins")) + 4 : x,
                compact ? coinsY : contentY + 44, TEXT, false);
        drawStatButtons(g, font, x, coinsBtnY(contentY, w), w, mouseX, mouseY, true, true, tooltipSink);

        int sanityY = sanityHeaderY(contentY, w);
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.sanity"),
                x, sanityY, MUTED, false);
        String sanityText = moodOk
                ? String.format("%.0f%%", sanity * 100f)
                : Component.translatable("screen.qihai.admin_panel.info.sanity.na").getString();
        drawFittedLeft(g, font, Component.literal(sanityText),
                compact ? x + font.width(Component.translatable("screen.qihai.admin_panel.info.sanity")) + 4 : x,
                compact ? sanityY : sanityY + 12,
                compact ? Math.max(16, w - font.width(Component.translatable("screen.qihai.admin_panel.info.sanity")) - 4) : w,
                TEXT, false, mouseX, mouseY, 10, tooltipSink);
        drawStatButtons(g, font, x, sanityBtnY(contentY, w), w, mouseX, mouseY, false, moodOk, tooltipSink);

        int hintY = compact ? sanityBtnY(contentY, w) + 32 : contentY + 172;
        if (hintY + 12 <= contentY + contentH) {
            g.drawWordWrap(font, Component.translatable("screen.qihai.admin_panel.info.stats_hint"),
                    x, hintY, w, MUTED);
        }
    }

    private static void drawStatButtons(
            GuiGraphics g,
            Font font,
            int x,
            int y,
            int w,
            int mouseX,
            int mouseY,
            boolean coins,
            boolean enabled,
            Consumer<Component> tooltipSink) {
        String[] labels = coins
                ? new String[]{"-100", "-10", "-1", "+1", "+10", "+100"}
                : new String[]{"-100%", "-10%", "-1%", "+1%", "+10%", "+100%"};
        int gap = 2;
        boolean twoRows = statsTwoRows(w);
        int cols = twoRows ? 3 : labels.length;
        int btnH = twoRows ? 13 : INFO_BTN_H;
        int btnW = Math.min(INFO_BTN_W, Math.max(1, (w - gap * (cols - 1)) / cols));
        for (int i = 0; i < labels.length; i++) {
            int col = i % cols;
            int row = i / cols;
            int bx = x + col * (btnW + gap);
            int by = y + row * (btnH + gap);
            boolean hover = enabled && mouseX >= bx && mouseX < bx + btnW
                    && mouseY >= by && mouseY < by + btnH;
            int bg = !enabled ? 0x44332218 : (hover ? 0xAA5A4020 : 0x88503018);
            g.fill(bx, by, bx + btnW, by + btnH, bg);
            g.renderOutline(bx, by, btnW, btnH, enabled ? (hover ? GOLD : BORDER) : MUTED);
            drawFittedCentered(g, font, Component.literal(labels[i]), bx, by, btnW, btnH,
                    enabled ? TEXT : MUTED, mouseX, mouseY, tooltipSink);
        }
    }

    private static boolean clickStatButtons(
            String selectedPlayerName,
            double mouseX,
            double mouseY,
            int x,
            int y,
            int w,
            boolean coins,
            boolean enabled,
            Runnable playClick) {
        if (!enabled || selectedPlayerName == null) {
            return false;
        }
        float[] deltas = coins
                ? new float[]{-100f, -10f, -1f, 1f, 10f, 100f}
                : new float[]{-1f, -0.10f, -0.01f, 0.01f, 0.10f, 1f};
        int gap = 2;
        boolean twoRows = statsTwoRows(w);
        int cols = twoRows ? 3 : deltas.length;
        int btnH = twoRows ? 13 : INFO_BTN_H;
        int btnW = Math.min(INFO_BTN_W, Math.max(1, (w - gap * (cols - 1)) / cols));
        for (int i = 0; i < deltas.length; i++) {
            int col = i % cols;
            int row = i / cols;
            int bx = x + col * (btnW + gap);
            int by = y + row * (btnH + gap);
            if (mouseX >= bx && mouseX < bx + btnW && mouseY >= by && mouseY < by + btnH) {
                ClientPlayNetworking.send(new AdminPanelInfoAdjustC2SPayload(
                        selectedPlayerName, coins, deltas[i]));
                playClick.run();
                return true;
            }
        }
        return false;
    }
}
