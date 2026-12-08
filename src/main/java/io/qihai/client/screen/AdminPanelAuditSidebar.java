package io.qihai.client.screen;

import io.qihai.client.admin.AdminPanelAuditClient;
import io.qihai.content.admin.AdminPanelAuditLog;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

import static io.qihai.client.screen.AdminPanelRenderWidgets.*;

/**
 * Collapsible right-hand super-admin audit log sidebar for {@link AdminPanelScreen}.
 */
final class AdminPanelAuditSidebar {

    private static final int AUDIT_LINE_H = 22;
    private static final int AUDIT_TOGGLE_W = 16;
    private static final int AUDIT_TOGGLE_H = 14;
    private static final DateTimeFormatter AUDIT_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private boolean collapsed;
    private int scroll;
    private int maxScroll;

    boolean canView() {
        return AdminPanelAuditClient.canView();
    }

    boolean isCollapsed() {
        return collapsed;
    }

    boolean isExpanded() {
        return canView() && !collapsed;
    }

    int toggleX(int panelX, int panelW) {
        return panelX + panelW - PANEL_PAD - AUDIT_TOGGLE_W;
    }

    int toggleY(int panelY) {
        return panelY + 5;
    }

    void drawToggleButton(
            GuiGraphics g,
            Font font,
            int panelX,
            int panelY,
            int panelW,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        int x = toggleX(panelX, panelW);
        int y = toggleY(panelY);
        boolean hover = mouseX >= x && mouseX < x + AUDIT_TOGGLE_W
                && mouseY >= y && mouseY < y + AUDIT_TOGGLE_H;
        g.fill(x, y, x + AUDIT_TOGGLE_W, y + AUDIT_TOGGLE_H, hover ? 0xAA5A4020 : 0x663A2814);
        g.renderOutline(x, y, AUDIT_TOGGLE_W, AUDIT_TOGGLE_H, hover ? GOLD : BORDER);
        g.drawCenteredString(font, collapsed ? "<" : ">",
                x + AUDIT_TOGGLE_W / 2, y + 3, hover ? GOLD : MUTED);
        if (hover) {
            tooltipSink.accept(Component.translatable("screen.qihai.admin_panel.audit.title"));
        }
    }

    boolean clickToggle(double mouseX, double mouseY, int panelX, int panelY, int panelW) {
        if (!canView()) {
            return false;
        }
        int x = toggleX(panelX, panelW);
        int y = toggleY(panelY);
        if (mouseX >= x && mouseX < x + AUDIT_TOGGLE_W
                && mouseY >= y && mouseY < y + AUDIT_TOGGLE_H) {
            collapsed = !collapsed;
            return true;
        }
        return false;
    }

    boolean mouseScrolled(
            double mouseX,
            double mouseY,
            double scrollY,
            int auditX,
            int auditW,
            int contentY,
            int contentH) {
        if (isExpanded()
                && mouseX >= auditX && mouseX < auditX + auditW
                && mouseY >= contentY && mouseY < contentY + contentH
                && maxScroll > 0) {
            scroll = Mth.clamp(scroll - (int) (scrollY * AUDIT_LINE_H), 0, maxScroll);
            return true;
        }
        return false;
    }

    void renderColumn(
            GuiGraphics g,
            Font font,
            int auditX,
            int auditW,
            int contentY,
            int contentH,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        if (auditW <= 0) {
            return;
        }
        g.fill(auditX - 4, contentY - 2, auditX, contentY + contentH + 2, 0x338B6914);
        drawFittedLeft(g, font, Component.translatable("screen.qihai.admin_panel.audit.title")
                        .withStyle(ChatFormatting.BOLD),
                auditX, contentY, Math.max(20, auditW), GOLD, false, mouseX, mouseY, 10, tooltipSink);
        int listTop = contentY + 14;
        int listH = Math.max(1, contentH - 14);
        int textMaxW = Math.max(16, auditW - SCROLL_W - 5);
        List<AdminPanelAuditLog.Entry> entries = AdminPanelAuditClient.entries();
        maxScroll = Math.max(0, entries.size() * AUDIT_LINE_H - listH);
        scroll = Mth.clamp(scroll, 0, maxScroll);
        g.fill(auditX, listTop, auditX + auditW, listTop + listH, 0x22000000);
        g.enableScissor(auditX, listTop, auditX + auditW, listTop + listH);
        if (entries.isEmpty()) {
            drawFittedLeft(g, font, Component.translatable("screen.qihai.admin_panel.audit.empty"),
                    auditX + 4, listTop + 4, textMaxW, MUTED, false, mouseX, mouseY, 10, tooltipSink);
        } else {
            int startIndex = Math.max(0, entries.size() - 1 - (scroll + listH) / AUDIT_LINE_H - 2);
            for (int i = startIndex; i < entries.size(); i++) {
                int lineY = listTop + (i * AUDIT_LINE_H) - scroll;
                if (lineY + AUDIT_LINE_H < listTop || lineY > listTop + listH) {
                    continue;
                }
                AdminPanelAuditLog.Entry e = entries.get(i);
                String time = LocalDateTime.ofInstant(Instant.ofEpochMilli(e.timeMs()), ZoneId.systemDefault())
                        .format(AUDIT_TIME);
                String headerFull = time + " " + e.actor();
                Component headerShown = ellipsize(font, Component.literal(headerFull), textMaxW);
                g.drawString(font, headerShown, auditX + 3, lineY + 1, MUTED, false);
                Object[] args = e.args().toArray();
                Component action = Component.translatable(e.actionKey(), args);
                String actionFull = action.getString();
                Component actionShown = ellipsize(font, action, textMaxW);
                g.drawString(font, actionShown, auditX + 3, lineY + 11, TEXT, false);
                boolean rowHover = mouseX >= auditX && mouseX < auditX + auditW - SCROLL_W
                        && mouseY >= Math.max(listTop, lineY)
                        && mouseY < Math.min(listTop + listH, lineY + AUDIT_LINE_H);
                if (rowHover && (!headerShown.getString().equals(headerFull)
                        || !actionShown.getString().equals(actionFull))) {
                    tooltipSink.accept(Component.literal(headerFull + " - " + actionFull));
                }
            }
        }
        g.disableScissor();
        renderScrollbar(g, auditX + auditW - SCROLL_W, listTop, listH, scroll, maxScroll);
    }
}
