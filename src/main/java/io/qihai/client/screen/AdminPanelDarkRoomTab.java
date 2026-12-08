package io.qihai.client.screen;

import io.qihai.client.admin.AdminPanelDarkRoomClient;
import io.qihai.network.AdminPanelDarkRoomToggleC2SPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static io.qihai.client.screen.AdminPanelRenderWidgets.*;

/**
 * Dark-room exclusion dual-column tab controller for {@link AdminPanelScreen}.
 */
final class AdminPanelDarkRoomTab {

    private final List<PlayerRow> leftRows = new ArrayList<>();
    private final List<PlayerRow> rightRows = new ArrayList<>();
    private int leftScroll;
    private int leftMaxScroll;
    private int rightScroll;
    private int rightMaxScroll;

    void resetScroll() {
        leftScroll = 0;
        rightScroll = 0;
    }

    void refreshLists(
            List<PlayerRow> allRows,
            Predicate<String> matchesPlayerSearch,
            int contentY,
            int contentH) {
        leftRows.clear();
        rightRows.clear();
        for (PlayerRow row : allRows) {
            if (!matchesPlayerSearch.test(row.name())) {
                continue;
            }
            if (AdminPanelDarkRoomClient.contains(row.name())) {
                rightRows.add(row);
            } else {
                leftRows.add(row);
            }
        }
        int listH = listHeight(contentY, contentH);
        leftMaxScroll = Math.max(0, leftRows.size() * ROW_H - listH);
        rightMaxScroll = Math.max(0, rightRows.size() * ROW_H - listH);
        leftScroll = Mth.clamp(leftScroll, 0, leftMaxScroll);
        rightScroll = Mth.clamp(rightScroll, 0, rightMaxScroll);
    }

    void render(
            GuiGraphics g,
            Font font,
            String playerSearch,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        int leftW = (int) (contentW * 0.48F);
        int rightX = contentX + leftW + GAP;
        int rightW = contentW - leftW - GAP;
        int titleY = titleY(contentY);
        int listTop = listTop(contentY);
        int listH = listHeight(contentY, contentH);

        g.drawString(font, Component.translatable("screen.qihai.admin_panel.dark_room.players")
                        .withStyle(ChatFormatting.BOLD),
                contentX, titleY, TEXT, false);
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.dark_room.room")
                        .withStyle(ChatFormatting.BOLD),
                rightX, titleY, TEXT, false);

        renderColumn(g, font, playerSearch, mouseX, mouseY, contentX, leftW, listTop, listH,
                leftRows, leftScroll, false, tooltipSink);
        renderScrollbar(g, contentX + leftW - SCROLL_W - 1, listTop, listH, leftScroll, leftMaxScroll);

        g.fill(contentX + leftW + 2, listTop, contentX + leftW + 4, listTop + listH, 0x338B6914);

        renderColumn(g, font, playerSearch, mouseX, mouseY, rightX, rightW, listTop, listH,
                rightRows, rightScroll, true, tooltipSink);
        renderScrollbar(g, rightX + rightW - SCROLL_W - 1, listTop, listH, rightScroll, rightMaxScroll);
    }

    boolean mouseClicked(
            double mouseX,
            double mouseY,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            Runnable playClick) {
        int leftW = (int) (contentW * 0.48F);
        int rightX = contentX + leftW + GAP;
        int rightW = contentW - leftW - GAP;
        int listTop = listTop(contentY);
        int listH = listHeight(contentY, contentH);

        if (clickColumn(mouseX, mouseY, contentX, leftW, listTop, listH, leftRows, leftScroll, true, playClick)) {
            return true;
        }
        return clickColumn(mouseX, mouseY, rightX, rightW, listTop, listH, rightRows, rightScroll, false, playClick);
    }

    boolean mouseScrolled(
            double mouseX,
            double mouseY,
            double scrollY,
            int contentX,
            int contentY,
            int contentW,
            int contentH) {
        int leftW = (int) (contentW * 0.48F);
        int rightX = contentX + leftW + GAP;
        int rightW = contentW - leftW - GAP;
        int listTop = listTop(contentY);
        int listH = listHeight(contentY, contentH);
        if (mouseX >= contentX && mouseX < contentX + leftW
                && mouseY >= listTop && mouseY < listTop + listH && leftMaxScroll > 0) {
            leftScroll = Mth.clamp(leftScroll - (int) (scrollY * ROW_H), 0, leftMaxScroll);
            return true;
        }
        if (mouseX >= rightX && mouseX < rightX + rightW
                && mouseY >= listTop && mouseY < listTop + listH && rightMaxScroll > 0) {
            rightScroll = Mth.clamp(rightScroll - (int) (scrollY * ROW_H), 0, rightMaxScroll);
            return true;
        }
        return false;
    }

    private static int titleY(int contentY) {
        return contentY + SEARCH_H + SEARCH_GAP;
    }

    private static int listTop(int contentY) {
        return titleY(contentY) + 12;
    }

    private static int listHeight(int contentY, int contentH) {
        return Math.max(1, contentY + contentH - listTop(contentY));
    }

    private static void renderColumn(
            GuiGraphics g,
            Font font,
            String playerSearch,
            int mouseX,
            int mouseY,
            int x,
            int w,
            int listTop,
            int listH,
            List<PlayerRow> list,
            int scroll,
            boolean inRoom,
            Consumer<Component> tooltipSink) {
        g.enableScissor(x, listTop, x + w - SCROLL_W - 2, listTop + listH);
        int y = listTop - scroll;
        for (int i = 0; i < list.size(); i++) {
            PlayerRow row = list.get(i);
            int rowY = y + i * ROW_H;
            if (rowY + ROW_H < listTop || rowY > listTop + listH) {
                continue;
            }
            boolean hover = mouseX >= x && mouseX < x + w - SCROLL_W - 2
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= listTop && mouseY < listTop + listH;
            int rowBg = hover ? 0x33FFFFFF : 0x001A1008;
            if (inRoom) {
                rowBg = blendColors(rowBg, 0x44281848, 0.7F);
            }
            g.fill(x, rowY, x + w - SCROLL_W - 2, rowY + ROW_H - 4, rowBg);

            int faceX = x + 6;
            int faceY = rowY + (ROW_H - 4 - FACE) / 2;
            PlayerFaceRenderer.draw(g, row.skin(), faceX, faceY, FACE);
            int nameX = faceX + FACE + 8;
            int nameMaxW = Math.max(12, x + w - SCROLL_W - 4 - nameX);
            drawFittedLeft(g, font, Component.literal(row.name()), nameX, rowY + 12, nameMaxW, TEXT, false,
                    mouseX, mouseY, 10, tooltipSink);
        }
        g.disableScissor();
        if (list.isEmpty()) {
            boolean searching = playerSearch != null && !playerSearch.isBlank();
            String emptyKey = searching
                    ? "screen.qihai.admin_panel.roles.player_search.empty"
                    : inRoom
                    ? "screen.qihai.admin_panel.dark_room.empty_room"
                    : "screen.qihai.admin_panel.dark_room.empty_players";
            g.drawCenteredString(font, Component.translatable(emptyKey),
                    x + (w - SCROLL_W) / 2, listTop + listH / 2, MUTED);
        }
    }

    private static boolean clickColumn(
            double mouseX,
            double mouseY,
            int x,
            int w,
            int listTop,
            int listH,
            List<PlayerRow> list,
            int scroll,
            boolean add,
            Runnable playClick) {
        if (mouseY < listTop || mouseY >= listTop + listH
                || mouseX < x || mouseX >= x + w - SCROLL_W - 2) {
            return false;
        }
        int y = listTop - scroll;
        for (int i = 0; i < list.size(); i++) {
            PlayerRow row = list.get(i);
            int rowY = y + i * ROW_H;
            int faceX = x + 6;
            int faceY = rowY + (ROW_H - 4 - FACE) / 2;
            boolean hitFace = mouseX >= faceX && mouseX < faceX + FACE
                    && mouseY >= faceY && mouseY < faceY + FACE;
            boolean hitRow = mouseX >= x && mouseX < x + w - SCROLL_W - 2
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4;
            if (hitFace || hitRow) {
                ClientPlayNetworking.send(new AdminPanelDarkRoomToggleC2SPayload(row.name(), add));
                playClick.run();
                return true;
            }
        }
        return false;
    }
}
