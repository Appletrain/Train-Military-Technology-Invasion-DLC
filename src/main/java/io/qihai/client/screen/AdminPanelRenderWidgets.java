package io.qihai.client.screen;

import io.qihai.client.admin.AdminPanelInfoClient;
import io.qihai.client.admin.AdminPanelRoleClient;
import io.qihai.network.AdminPanelInfoSyncS2CPayload;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.agmas.harpymodloader.modded_murder.PlayerRoleWeightManager;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.List;
import java.util.function.Consumer;

/**
 * Shared palette constants, lightweight row records, and fitted drawing primitives
 * for {@link AdminPanelScreen} and its extracted tab controllers.
 */
final class AdminPanelRenderWidgets {

    static final int BG_TOP = 0xD81A1008;
    static final int BG_BOTTOM = 0xD820140A;
    static final int BORDER = 0xFF8B6914;
    static final int GOLD = 0xFFD4AF37;
    static final int TEXT = 0xFFFFF4DC;
    static final int MUTED = 0xFF9E8B6E;
    static final int GREEN = 0xFF72C17B;
    static final int RED = 0xFFE06B65;

    static final int TAB_BAR_H = 22;
    static final int TAB_GAP = 3;
    static final int PANEL_PAD = 10;
    static final int BANNER_H = 28;
    static final int ROW_H = 42;
    static final int ROLE_ROW_H = 22;
    static final int FACE = 26;
    static final int DUMMY_AVATAR = 16;
    static final int DUMMY_AVATAR_GAP = 4;
    static final int SCROLL_W = 5;
    static final int TOGGLE_W = 52;
    static final int TOGGLE_H = 18;
    static final int APPLY_H = 22;
    static final int GAP = 8;
    static final int SEARCH_H = 16;
    static final int SEARCH_GAP = 4;
    static final int FACTION_H = 16;
    static final int INFO_SLOT = 18;
    static final int INFO_ACTION_ROW = 12;
    static final int INFO_BTN_W = 34;
    static final int INFO_BTN_H = 16;

    private AdminPanelRenderWidgets() {
    }

    record PlayerRow(String name, ResourceLocation skin, boolean owner) {
    }

    record RoleRow(SRERole role) {
    }

    /** 与角色介绍页同一套阵营划分。未知阵营归入中立，避免选不中。 */
    enum Faction {
        INNOCENT("screen.qihai.admin_panel.roles.faction.innocent", 0xFF44BB66),
        VIGILANTE("screen.qihai.admin_panel.roles.faction.vigilante", 0xFF22BBCC),
        KILLER("screen.qihai.admin_panel.roles.faction.killer", 0xFFCC2233),
        NEUTRAL_KILLER("screen.qihai.admin_panel.roles.faction.neutral_killer", 0xFFAA44CC),
        NEUTRAL("screen.qihai.admin_panel.roles.faction.neutral", 0xFFCCAA22);

        final String labelKey;
        final int color;

        Faction(String labelKey, int color) {
            this.labelKey = labelKey;
            this.color = color;
        }
    }

    static boolean matchesFaction(SRERole role, int selectedFaction) {
        int type = PlayerRoleWeightManager.getRoleType(role);
        Faction[] factions = Faction.values();
        Faction faction = factions[Math.max(0, Math.min(selectedFaction, factions.length - 1))];
        return switch (faction) {
            case INNOCENT -> type == 0 || type == 1;
            case VIGILANTE -> type == 5;
            case KILLER -> type == 4;
            case NEUTRAL_KILLER -> type == 3;
            case NEUTRAL -> type == 2 || type < 0;
        };
    }

    static int[] factionButtonWidths(Font font, int totalW, int gap) {
        Faction[] factions = Faction.values();
        int[] ideal = new int[factions.length];
        for (int i = 0; i < factions.length; i++) {
            ideal[i] = font.width(Component.translatable(factions[i].labelKey)) + 8;
        }
        return AdminPanelLayout.distributeWidths(totalW, gap, ideal, true);
    }

    static void renderFactionBar(
            GuiGraphics g,
            Font font,
            int selectedFaction,
            int mouseX,
            int mouseY,
            int x,
            int y,
            int totalW,
            Consumer<Component> tooltipSink) {
        Faction[] factions = Faction.values();
        int gap = 2;
        int[] widths = factionButtonWidths(font, totalW, gap);
        int bx = x;
        for (int i = 0; i < factions.length; i++) {
            Faction faction = factions[i];
            int w = widths[i];
            boolean selected = i == selectedFaction;
            boolean hover = mouseX >= bx && mouseX < bx + w && mouseY >= y && mouseY < y + FACTION_H;
            int bg = selected
                    ? blendColors(0xFF1A1008, faction.color, 0.55F)
                    : hover ? blendColors(0xFF1A1008, faction.color, 0.28F) : 0xCC1A1008;
            g.fill(bx, y, bx + w, y + FACTION_H, bg);
            g.renderOutline(bx, y, w, FACTION_H, selected || hover ? faction.color : BORDER);
            drawFittedCentered(g, font, Component.translatable(faction.labelKey),
                    bx, y, w, FACTION_H, selected ? TEXT : MUTED, mouseX, mouseY, tooltipSink);
            bx += w + gap;
        }
    }

    static int hitFactionBar(Font font, double mouseX, double mouseY, int x, int y, int totalW) {
        if (mouseY < y || mouseY >= y + FACTION_H) {
            return -1;
        }
        Faction[] factions = Faction.values();
        int gap = 2;
        int[] widths = factionButtonWidths(font, totalW, gap);
        int bx = x;
        for (int i = 0; i < factions.length; i++) {
            int w = widths[i];
            if (mouseX >= bx && mouseX < bx + w) {
                return i;
            }
            bx += w + gap;
        }
        return -1;
    }

    static void drawActionButton(
            GuiGraphics g,
            Font font,
            int mouseX,
            int mouseY,
            int x,
            int y,
            int w,
            boolean enabled,
            String labelKey,
            int hoverBg,
            int idleBg,
            int accent,
            Consumer<Component> tooltipSink) {
        boolean hover = enabled && hitActionButton(mouseX, mouseY, x, y, w);
        int bg = !enabled ? 0x66443322 : (hover ? hoverBg : idleBg);
        g.fill(x, y, x + w, y + APPLY_H, bg);
        g.renderOutline(x, y, w, APPLY_H, enabled ? (hover ? GOLD : accent) : MUTED);
        drawFittedCentered(g, font, Component.translatable(labelKey),
                x, y, w, APPLY_H, enabled ? TEXT : MUTED, mouseX, mouseY, tooltipSink);
    }

    static boolean hitActionButton(double mouseX, double mouseY, int x, int y, int w) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + APPLY_H;
    }

    static AdminPanelInfoSyncS2CPayload.InvSlot slotAt(
            List<AdminPanelInfoSyncS2CPayload.InvSlot> slots, int index) {
        if (index < 0 || index >= slots.size()) {
            return null;
        }
        return slots.get(index);
    }

    static void drawInvSlot(
            GuiGraphics g,
            Font font,
            int x,
            int y,
            int size,
            AdminPanelInfoSyncS2CPayload.InvSlot slot,
            int mouseX,
            int mouseY,
            boolean selected,
            Consumer<Component> tooltipSink) {
        g.fill(x, y, x + size - 1, y + size - 1, 0x66000000);
        g.renderOutline(x, y, size - 1, size - 1, selected ? GOLD : 0xFF5A4A30);
        ItemStack stack = AdminPanelInfoClient.toStack(slot);
        if (!stack.isEmpty()) {
            if (size < INFO_SLOT) {
                float itemScale = Math.max(0.5F, (size - 2) / 16.0F);
                g.pose().pushPose();
                g.pose().translate(x + 1, y + 1, 0.0F);
                g.pose().scale(itemScale, itemScale, 1.0F);
                g.renderItem(stack, 0, 0);
                g.renderItemDecorations(font, stack, 0, 0);
                g.pose().popPose();
            } else {
                g.renderItem(stack, x + 1, y + 1);
                g.renderItemDecorations(font, stack, x + 1, y + 1);
            }
        }
        if (mouseX >= x && mouseX < x + size - 1 && mouseY >= y && mouseY < y + size - 1
                && slot != null && slot.displayName() != null && !slot.displayName().isBlank()) {
            tooltipSink.accept(Component.literal(slot.displayName() + " ×" + slot.count()));
        }
    }

    static void drawCurrentRoleLabel(
            GuiGraphics g,
            Font font,
            String playerName,
            int x,
            int y,
            int maxW,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        drawRoleIdLabel(g, font, AdminPanelRoleClient.getRoleId(playerName), x, y,
                "screen.qihai.admin_panel.roles.none", maxW, mouseX, mouseY, tooltipSink);
    }

    static void drawRoleIdLabel(GuiGraphics g, Font font, ResourceLocation roleId, int x, int y, String emptyKey) {
        if (roleId == null) {
            g.drawString(font, Component.translatable(emptyKey), x, y, MUTED, false);
            return;
        }
        SRERole role = TMMRoles.ROLES.get(roleId);
        Component label = role != null
                ? RoleUtils.getRoleName(role)
                : Component.literal(roleId.toString());
        int color = role != null ? (role.color() | 0xFF000000) : MUTED;
        g.drawString(font, label, x, y, color, false);
    }

    static void drawRoleIdLabel(
            GuiGraphics g,
            Font font,
            ResourceLocation roleId,
            int x,
            int y,
            String emptyKey,
            int maxW,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        if (roleId == null) {
            drawFittedLeft(g, font, Component.translatable(emptyKey), x, y, maxW, MUTED, false,
                    mouseX, mouseY, 10, tooltipSink);
            return;
        }
        SRERole role = TMMRoles.ROLES.get(roleId);
        Component label = role != null
                ? RoleUtils.getRoleName(role)
                : Component.literal(roleId.toString());
        int color = role != null ? (role.color() | 0xFF000000) : MUTED;
        drawFittedLeft(g, font, label, x, y, maxW, color, false, mouseX, mouseY, 10, tooltipSink);
    }

    static void renderScrollbar(GuiGraphics g, int sx, int sy, int sh, int offset, int max) {
        if (max <= 0) {
            return;
        }
        g.fill(sx, sy, sx + SCROLL_W, sy + sh, 0x33000000);
        int thumbH = Math.max(18, sh * sh / (sh + max));
        int thumbY = sy + (int) ((sh - thumbH) * (offset / (float) max));
        g.fill(sx, thumbY, sx + SCROLL_W, thumbY + thumbH, GOLD);
    }

    static void drawFittedCentered(
            GuiGraphics g,
            Font font,
            Component text,
            int boxX,
            int boxY,
            int boxW,
            int boxH,
            int color,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        int pad = boxW <= 26 ? 2 : 6;
        int avail = Math.max(4, boxW - pad);
        int tw = font.width(text);
        boolean hover = mouseX >= boxX && mouseX < boxX + boxW && mouseY >= boxY && mouseY < boxY + boxH;
        if (tw <= avail) {
            g.drawCenteredString(font, text, boxX + boxW / 2, boxY + Math.max(1, (boxH - font.lineHeight) / 2), color);
            return;
        }
        float minScale = boxW <= 26 ? 0.55F : 0.70F;
        float scale = Math.max(minScale, (float) avail / tw);
        int maxUnscaled = Math.max(4, (int) (avail / scale));
        Component shown = tw > maxUnscaled ? ellipsize(font, text, maxUnscaled) : text;
        int shownW = font.width(shown);
        g.pose().pushPose();
        g.pose().translate(boxX + boxW / 2.0F, boxY + boxH / 2.0F, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, shown, -shownW / 2, -font.lineHeight / 2, color, true);
        g.pose().popPose();
        if (hover && (tw > maxUnscaled || scale < 0.85F)) {
            tooltipSink.accept(text);
        }
    }

    static void drawFittedLeft(
            GuiGraphics g,
            Font font,
            Component text,
            int x,
            int y,
            int maxW,
            int color,
            boolean shadow,
            int mouseX,
            int mouseY,
            int hoverH,
            Consumer<Component> tooltipSink) {
        int avail = Math.max(4, maxW);
        int tw = font.width(text);
        if (tw <= avail) {
            g.drawString(font, text, x, y, color, shadow);
            return;
        }
        Component shown = ellipsize(font, text, avail);
        g.drawString(font, shown, x, y, color, shadow);
        if (mouseX >= x && mouseX < x + avail && mouseY >= y - 1 && mouseY < y + hoverH) {
            tooltipSink.accept(text);
        }
    }

    static Component ellipsize(Font font, Component text, int maxW) {
        if (font.width(text) <= maxW) {
            return text;
        }
        String ellipsis = "...";
        int ellW = font.width(ellipsis);
        if (maxW <= ellW) {
            return Component.literal(ellipsis).withStyle(text.getStyle());
        }
        String trimmed = font.plainSubstrByWidth(text.getString(), maxW - ellW);
        return Component.literal(trimmed + ellipsis).withStyle(text.getStyle());
    }

    static int blendColors(int c1, int c2, float t) {
        int a1 = c1 >>> 24, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = c2 >>> 24, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        return ((int) (a1 + (a2 - a1) * t) << 24)
                | ((int) (r1 + (r2 - r1) * t) << 16)
                | ((int) (g1 + (g2 - g1) * t) << 8)
                | (int) (b1 + (b2 - b1) * t);
    }
}
