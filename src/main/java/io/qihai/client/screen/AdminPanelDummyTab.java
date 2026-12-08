package io.qihai.client.screen;

import io.qihai.client.admin.AdminPanelDummyClient;
import io.qihai.content.admin.DummyShopAvatarRoles;
import io.qihai.content.entity.TrainingDummyEntity;
import io.qihai.content.entity.TrainingDummySkin;
import io.qihai.network.AdminPanelDummyBuyShopC2SPayload;
import io.qihai.network.AdminPanelDummyChangeRoleC2SPayload;
import io.qihai.network.AdminPanelDummyClickC2SPayload;
import io.qihai.network.AdminPanelDummyInfoRefreshC2SPayload;
import io.qihai.network.AdminPanelDummyInfoSyncS2CPayload;
import io.qihai.network.AdminPanelDummyLockC2SPayload;
import io.qihai.network.AdminPanelDummyParticipateC2SPayload;
import io.qihai.network.AdminPanelDummyRefreshC2SPayload;
import io.qihai.network.AdminPanelDummyRemoveC2SPayload;
import io.qihai.network.AdminPanelDummySelectAvatarC2SPayload;
import io.qihai.network.AdminPanelDummySelectSlotC2SPayload;
import io.qihai.network.AdminPanelDummySyncS2CPayload;
import io.qihai.network.AdminPanelDummyUseSkillC2SPayload;
import io.qihai.network.AdminPanelInfoSyncS2CPayload;
import io.qihai.network.AdminPanelSpawnDummyC2SPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameType;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import static io.qihai.client.screen.AdminPanelRenderWidgets.*;

/**
 * Training dummy management tab controller (spawn, hotbar, skill/click controls,
 * role assignment, shop purchases, and avatar target selection) for {@link AdminPanelScreen}.
 */
final class AdminPanelDummyTab {

    private int dummyScroll;
    private int dummyMaxScroll;
    private int dummyRoleScroll;
    private int dummyRoleMaxScroll;
    private int dummyShopScroll;
    private int dummyShopMaxScroll;
    private int dummyAvatarScroll;
    private int dummyAvatarMaxScroll;
    private UUID dummySwapperFirst;
    private String dummyName = TrainingDummySkin.DEFAULT_NAME;
    private EditBox dummyNameBox;
    private boolean dummySpawnFormOpen = true;
    private UUID selectedDummyId;
    private int dummyInvPage;
    private int dummyClickIntervalSec = 1;
    private boolean dummyClickRepeatMode;
    private boolean dummyLeftRepeating;
    private boolean dummyRightRepeating;
    private long lastDummyRefreshGameTime = -1L;
    private long lastDummyInfoRefreshGameTime = -1L;

    EditBox initNameBox(Font font, int contentX, int contentY, int contentW) {
        dummyNameBox = new EditBox(font, rightX(contentX, contentW), nameBoxY(contentY), rightW(contentW), SEARCH_H,
                Component.translatable("screen.qihai.admin_panel.training_dummy.name"));
        dummyNameBox.setMaxLength(TrainingDummyEntity.MAX_NAME_LENGTH);
        dummyNameBox.setValue(dummyName);
        dummyNameBox.setHint(Component.translatable("screen.qihai.admin_panel.training_dummy.name")
                .withStyle(ChatFormatting.DARK_GRAY));
        dummyNameBox.setResponder(text -> dummyName = text);
        return dummyNameBox;
    }

    void layoutNameBox(boolean activeTab, int contentX, int contentY, int contentW) {
        if (dummyNameBox == null) {
            return;
        }
        boolean show = activeTab && dummySpawnFormOpen;
        dummyNameBox.setVisible(show);
        if (!show) {
            dummyNameBox.setFocused(false);
            return;
        }
        dummyNameBox.setX(rightX(contentX, contentW));
        dummyNameBox.setY(nameBoxY(contentY));
        dummyNameBox.setWidth(Math.max(40, rightW(contentW) - spawnToggleW() - 4));
    }

    void resetScroll() {
        dummyScroll = 0;
    }

    void onTabSelected(Minecraft mc) {
        lastDummyRefreshGameTime = mc != null && mc.level != null ? mc.level.getGameTime() : -1L;
        ClientPlayNetworking.send(new AdminPanelDummyRefreshC2SPayload());
    }

    void tick(Minecraft mc, long gt) {
        if (lastDummyRefreshGameTime < 0 || gt - lastDummyRefreshGameTime >= 40L) {
            lastDummyRefreshGameTime = gt;
            ClientPlayNetworking.send(new AdminPanelDummyRefreshC2SPayload());
        }
        if (selectedDummyId != null && (lastDummyInfoRefreshGameTime < 0 || gt - lastDummyInfoRefreshGameTime >= 40L)) {
            requestDummyInfoRefresh(mc);
        }
    }

    void onDummySynced(boolean activeTab, int contentX, int contentY, int contentW, int contentH) {
        if (selectedDummyId != null && !AdminPanelDummyClient.contains(selectedDummyId)) {
            selectedDummyId = null;
            dummyInvPage = 0;
            dummySpawnFormOpen = true;
            dummyLeftRepeating = false;
            dummyRightRepeating = false;
            layoutNameBox(activeTab, contentX, contentY, contentW);
            AdminPanelDummyClient.clearInfo();
        }
        refreshDummyScroll(contentY, contentH);
    }

    void render(
            GuiGraphics g,
            Font font,
            Minecraft mc,
            List<RoleRow> visibleRoleRows,
            int selectedFaction,
            ResourceLocation selectedRoleId,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        refreshDummyScroll(contentY, contentH);
        int leftW = leftW(contentW);
        int listTop = listTop(contentY);
        int listH = listHeight(contentY, contentH);
        List<AdminPanelDummySyncS2CPayload.Entry> entries = AdminPanelDummyClient.entries();

        drawFittedLeft(g, font, Component.translatable("screen.qihai.admin_panel.training_dummy.count", entries.size())
                        .withStyle(ChatFormatting.BOLD),
                contentX, contentY, Math.max(20, leftW - 4), TEXT, false, mouseX, mouseY, 10, tooltipSink);

        g.enableScissor(contentX, listTop, contentX + leftW - SCROLL_W - 2, listTop + listH);
        int y = listTop - dummyScroll;
        ResourceLocation skin = TrainingDummySkin.TEXTURE;
        for (int i = 0; i < entries.size(); i++) {
            AdminPanelDummySyncS2CPayload.Entry entry = entries.get(i);
            int rowY = y + i * ROW_H;
            if (rowY + ROW_H < listTop || rowY > listTop + listH) {
                continue;
            }
            boolean selected = selectedDummyId != null && selectedDummyId.equals(entry.id());
            boolean hover = mouseX >= contentX && mouseX < contentX + leftW - SCROLL_W - 2
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= listTop && mouseY < listTop + listH;
            int bg = selected ? 0x554A3820 : (hover ? 0x33FFFFFF : 0x221A1008);
            g.fill(contentX, rowY, contentX + leftW - SCROLL_W - 2, rowY + ROW_H - 4, bg);
            if (selected) {
                g.fill(contentX, rowY, contentX + 2, rowY + ROW_H - 4, GOLD);
            }
            int faceX = contentX + 6;
            int faceY = rowY + (ROW_H - 4 - FACE) / 2;
            PlayerFaceRenderer.draw(g, skin, faceX, faceY, FACE);
            int nameX = faceX + FACE + 8;
            int nameMaxW = Math.max(12, contentX + leftW - SCROLL_W - 4 - nameX);
            drawFittedLeft(g, font, Component.literal(entry.name()), nameX, rowY + 12, nameMaxW, TEXT, false,
                    mouseX, mouseY, 10, tooltipSink);
        }
        g.disableScissor();
        renderScrollbar(g, contentX + leftW - SCROLL_W - 1, listTop, listH, dummyScroll, dummyMaxScroll);
        if (entries.isEmpty()) {
            g.drawCenteredString(font,
                    Component.translatable("screen.qihai.admin_panel.training_dummy.empty"),
                    contentX + (leftW - SCROLL_W) / 2, listTop + listH / 2, MUTED);
        }

        int roleColX = roleColX(contentX, contentW);
        g.fill(contentX + leftW + 2, contentY, contentX + leftW + 4, contentY + contentH, 0x338B6914);
        g.fill(roleColX - 2, contentY, roleColX, contentY + contentH, 0x338B6914);
        drawSpawnToggle(g, font, contentX, contentY, contentW, mouseX, mouseY, tooltipSink);
        if (dummySpawnFormOpen) {
            drawActionButton(g, font, mouseX, mouseY,
                    rightX(contentX, contentW), spawnButtonY(contentY), rightW(contentW),
                    true,
                    "screen.qihai.admin_panel.training_dummy.spawn",
                    0xAA5A4020, 0x88503018, GOLD, tooltipSink);
        }
        renderDummyInfo(g, font, mc, contentX, contentY, contentW, contentH, mouseX, mouseY, tooltipSink);
        renderDummyRolePicker(g, font, visibleRoleRows, selectedFaction, selectedRoleId,
                contentX, contentY, contentW, contentH, mouseX, mouseY, tooltipSink);
    }

    boolean mouseClicked(
            Font font,
            Minecraft mc,
            List<RoleRow> visibleRoleRows,
            int selectedFaction,
            IntConsumer onSelectFaction,
            ResourceLocation selectedRoleId,
            Consumer<ResourceLocation> onSelectRole,
            double mouseX,
            double mouseY,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            Runnable playClick) {
        int leftW = leftW(contentW);
        int listTop = listTop(contentY);
        int listH = listHeight(contentY, contentH);
        List<AdminPanelDummySyncS2CPayload.Entry> entries = AdminPanelDummyClient.entries();
        int y = listTop - dummyScroll;
        for (int i = 0; i < entries.size(); i++) {
            int rowY = y + i * ROW_H;
            if (mouseX >= contentX && mouseX < contentX + leftW - SCROLL_W - 2
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= listTop && mouseY < listTop + listH) {
                selectedDummyId = entries.get(i).id();
                dummySpawnFormOpen = false;
                layoutNameBox(true, contentX, contentY, contentW);
                dummyInvPage = 0;
                dummyRoleScroll = 0;
                dummyShopScroll = 0;
                dummyAvatarScroll = 0;
                dummySwapperFirst = null;
                dummyLeftRepeating = false;
                dummyRightRepeating = false;
                requestDummyInfoRefresh(mc);
                playClick.run();
                return true;
            }
        }
        if (hitSpawnToggle(mouseX, mouseY, contentX, contentY, contentW)) {
            dummySpawnFormOpen = !dummySpawnFormOpen;
            layoutNameBox(true, contentX, contentY, contentW);
            playClick.run();
            return true;
        }
        int rightX = rightX(contentX, contentW);
        int rightW = rightW(contentW);
        if (selectedDummyId != null) {
            if (hitNav(mouseX, mouseY, rightX, contentY, contentW)) {
                cycleHotbar(-1);
                playClick.run();
                return true;
            }
            if (hitNav(mouseX, mouseY, nextX(contentX, contentW), contentY, contentW)) {
                cycleHotbar(1);
                playClick.run();
                return true;
            }
            int slot = slotSize(contentW);
            int slotsX = slotsX(contentX, contentW);
            int rowY = invRowY(contentY);
            for (int i = 0; i < TrainingDummyEntity.HOTBAR_SIZE; i++) {
                int sx = slotsX + i * slot;
                if (mouseX >= sx && mouseX < sx + slot && mouseY >= rowY && mouseY < rowY + slot) {
                    selectHotbar(i);
                    playClick.run();
                    return true;
                }
            }
            if (hitActionButton(mouseX, mouseY, rightX, participateY(contentY, contentW), rightW)) {
                boolean next = !(AdminPanelDummyClient.matchesInfo(selectedDummyId)
                        && AdminPanelDummyClient.participating());
                ClientPlayNetworking.send(new AdminPanelDummyParticipateC2SPayload(selectedDummyId, next));
                playClick.run();
                return true;
            }
            if (hitActionButton(mouseX, mouseY, rightX, lockY(contentY, contentW), rightW)) {
                boolean next = !(AdminPanelDummyClient.matchesInfo(selectedDummyId)
                        && AdminPanelDummyClient.locked());
                ClientPlayNetworking.send(new AdminPanelDummyLockC2SPayload(selectedDummyId, next));
                playClick.run();
                return true;
            }
            if (clickClickControls(mouseX, mouseY, contentX, contentY, contentW, playClick)) {
                return true;
            }
            int skillY = skillY(contentY, contentW);
            int half = skillHalfW(contentW);
            if (hitActionButton(mouseX, mouseY, rightX, skillY, half)) {
                ClientPlayNetworking.send(new AdminPanelDummyUseSkillC2SPayload(selectedDummyId, false));
                playClick.run();
                return true;
            }
            if (hitActionButton(mouseX, mouseY, skillShiftX(contentX, contentW), skillY, half)) {
                ClientPlayNetworking.send(new AdminPanelDummyUseSkillC2SPayload(selectedDummyId, true));
                playClick.run();
                return true;
            }
            if (hitActionButton(mouseX, mouseY, rightX, exitY(contentY, contentW), rightW)) {
                ClientPlayNetworking.send(new AdminPanelDummyRemoveC2SPayload(selectedDummyId));
                playClick.run();
                return true;
            }
            if (clickShop(mc, mouseX, mouseY, contentX, contentY, contentW, contentH, playClick)) {
                return true;
            }
            if (clickAvatars(mc, mouseX, mouseY, contentX, contentY, contentW, contentH, playClick)) {
                return true;
            }
            int rx = roleColX(contentX, contentW);
            int rw = roleColW(contentW);
            int hitFaction = hitFactionBar(font, mouseX, mouseY, rx, roleBarY(contentY), rw);
            if (hitFaction >= 0) {
                if (selectedFaction != hitFaction) {
                    dummyRoleScroll = 0;
                    onSelectFaction.accept(hitFaction);
                    playClick.run();
                }
                return true;
            }
            int roleTop = roleListTop(contentY);
            int roleH = roleListHeight(contentY, contentH);
            int ry = roleTop - dummyRoleScroll;
            for (int i = 0; i < visibleRoleRows.size(); i++) {
                RoleRow rr = visibleRoleRows.get(i);
                int roleRowY = ry + i * ROLE_ROW_H;
                if (mouseX >= rx && mouseX < rx + rw
                        && mouseY >= roleRowY && mouseY < roleRowY + ROLE_ROW_H - 2
                        && mouseY >= roleTop && mouseY < roleTop + roleH) {
                    onSelectRole.accept(rr.role().identifier());
                    playClick.run();
                    return true;
                }
            }
            if (selectedRoleId != null
                    && hitActionButton(mouseX, mouseY, rx, applyY(contentY, contentH), rw)) {
                ClientPlayNetworking.send(new AdminPanelDummyChangeRoleC2SPayload(
                        selectedDummyId, selectedRoleId.toString()));
                playClick.run();
                return true;
            }
        }
        if (!dummySpawnFormOpen) {
            return false;
        }
        String typed = dummyNameBox != null ? dummyNameBox.getValue() : dummyName;
        String name = TrainingDummyEntity.sanitizeName(typed);
        if (name.isEmpty()) {
            name = TrainingDummySkin.DEFAULT_NAME;
        }
        dummyName = name;
        if (!hitActionButton(mouseX, mouseY, rightX, spawnButtonY(contentY), rightW)) {
            return false;
        }
        ClientPlayNetworking.send(new AdminPanelSpawnDummyC2SPayload(name));
        playClick.run();
        return true;
    }

    boolean mouseScrolled(
            Minecraft mc,
            double mouseX,
            double mouseY,
            double scrollY,
            int contentX,
            int contentY,
            int contentW,
            int contentH) {
        refreshDummyScroll(contentY, contentH);
        int leftW = leftW(contentW);
        int listTop = listTop(contentY);
        int listH = listHeight(contentY, contentH);
        if (dummyMaxScroll > 0
                && mouseX >= contentX && mouseX < contentX + leftW
                && mouseY >= listTop && mouseY < listTop + listH) {
            dummyScroll = Mth.clamp(dummyScroll - (int) (scrollY * ROW_H), 0, dummyMaxScroll);
            return true;
        }
        int rightX = rightX(contentX, contentW);
        int rightW = rightW(contentW);
        if (selectedDummyId != null && hitInvRow(mouseX, mouseY, contentX, contentY, contentW) && scrollY != 0) {
            cycleHotbar(-(int) Math.signum(scrollY));
            return true;
        }
        if (selectedDummyId != null && dummyShopMaxScroll > 0) {
            int shopTop = shopListTop(contentY, contentW);
            int shopH = shopListHeight(mc, contentY, contentW, contentH);
            if (mouseX >= rightX && mouseX < rightX + rightW
                    && mouseY >= shopTop && mouseY < shopTop + shopH) {
                dummyShopScroll = Mth.clamp(
                        dummyShopScroll - (int) (scrollY * ROLE_ROW_H), 0, dummyShopMaxScroll);
                return true;
            }
        }
        if (selectedDummyId != null && dummyAvatarMaxScroll > 0) {
            int avatarTop = avatarListTop(mc, contentY, contentW, contentH);
            int avatarH = avatarListHeight(mc, contentW);
            if (mouseX >= rightX && mouseX < rightX + rightW
                    && mouseY >= avatarTop && mouseY < avatarTop + avatarH) {
                dummyAvatarScroll = Mth.clamp(
                        dummyAvatarScroll - (int) (scrollY * avatarRowH()), 0, dummyAvatarMaxScroll);
                return true;
            }
        }
        if (selectedDummyId != null && dummyRoleMaxScroll > 0) {
            int roleTop = roleListTop(contentY);
            int roleH = roleListHeight(contentY, contentH);
            int rx = roleColX(contentX, contentW);
            int rw = roleColW(contentW);
            if (mouseX >= rx && mouseX < rx + rw
                    && mouseY >= roleTop && mouseY < roleTop + roleH) {
                dummyRoleScroll = Mth.clamp(
                        dummyRoleScroll - (int) (scrollY * ROLE_ROW_H), 0, dummyRoleMaxScroll);
                return true;
            }
        }
        return false;
    }

    private void renderDummyInfo(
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
        int x = rightX(contentX, contentW);
        int w = rightW(contentW);
        int top = infoTop(contentY);
        if (selectedDummyId == null) {
            drawFittedCentered(g, font,
                    Component.translatable("screen.qihai.admin_panel.training_dummy.select"),
                    x, top + 16, w, 12, MUTED, mouseX, mouseY, tooltipSink);
            return;
        }
        AdminPanelDummySyncS2CPayload.Entry selected = AdminPanelDummyClient.find(selectedDummyId);
        String titleName = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                ? AdminPanelDummyClient.infoName()
                : selected != null ? selected.name() : "";
        drawFittedLeft(g, font, Component.translatable("screen.qihai.admin_panel.training_dummy.info", titleName)
                        .withStyle(ChatFormatting.BOLD),
                x, top, w, TEXT, false, mouseX, mouseY, 10, tooltipSink);

        if (AdminPanelDummyClient.matchesInfo(selectedDummyId)) {
            dummyInvPage = AdminPanelDummyClient.selectedSlot();
        }
        dummyInvPage = Mth.clamp(dummyInvPage, 0, TrainingDummyEntity.HOTBAR_SIZE - 1);
        int rowY = invRowY(contentY);
        int navW = navW();
        int slot = slotSize(contentW);
        int navH = Math.max(navW, slot);
        drawNavButton(g, font, mouseX, mouseY, x, rowY, navW, navH,
                "screen.qihai.admin_panel.training_dummy.prev");
        List<AdminPanelInfoSyncS2CPayload.InvSlot> slots = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                ? AdminPanelDummyClient.inventory() : List.of();
        int slotsX = slotsX(contentX, contentW);
        for (int i = 0; i < TrainingDummyEntity.HOTBAR_SIZE; i++) {
            drawInvSlot(g, font, slotsX + i * slot, rowY, slot, slotAt(slots, i),
                    mouseX, mouseY, i == dummyInvPage, tooltipSink);
        }
        drawNavButton(g, font, mouseX, mouseY, nextX(contentX, contentW), rowY, navW, navH,
                "screen.qihai.admin_panel.training_dummy.next");
        g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.page",
                        dummyInvPage + 1, TrainingDummyEntity.HOTBAR_SIZE),
                x + w / 2, rowY + slot + 2, MUTED);
        renderDummyControls(g, font, mc, contentX, contentY, contentW, contentH, mouseX, mouseY, tooltipSink);
    }

    private void renderDummyControls(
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
        int x = rightX(contentX, contentW);
        int w = rightW(contentW);
        boolean participating = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                && AdminPanelDummyClient.participating();
        drawActionButton(g, font, mouseX, mouseY, x, participateY(contentY, contentW), w, true,
                participating
                        ? "screen.qihai.admin_panel.training_dummy.participate.on"
                        : "screen.qihai.admin_panel.training_dummy.participate.off",
                participating ? 0xAA3A6A3A : 0xAA6A2A2A,
                participating ? 0x882A5A42 : 0x885A2A2A,
                participating ? GREEN : RED, tooltipSink);
        boolean locked = !AdminPanelDummyClient.matchesInfo(selectedDummyId)
                || AdminPanelDummyClient.locked();
        drawActionButton(g, font, mouseX, mouseY, x, lockY(contentY, contentW), w, true,
                locked
                        ? "screen.qihai.admin_panel.training_dummy.lock.on"
                        : "screen.qihai.admin_panel.training_dummy.lock.off",
                locked ? 0xAA6A4A2A : 0xAA3A5A6A,
                locked ? 0x885A3A1A : 0x882A4A5A,
                locked ? 0xFFC8A07A : 0xFF7AA0C8, tooltipSink);
        renderClickControls(g, font, contentX, contentY, contentW, mouseX, mouseY, tooltipSink);
        int skillY = skillY(contentY, contentW);
        int half = skillHalfW(contentW);
        drawActionButton(g, font, mouseX, mouseY, x, skillY, half, true,
                "screen.qihai.admin_panel.training_dummy.use_skill",
                0xAA3A4A6A, 0x882A3A52, 0xFF7AA0C8, tooltipSink);
        drawActionButton(g, font, mouseX, mouseY, skillShiftX(contentX, contentW), skillY, half, true,
                "screen.qihai.admin_panel.training_dummy.use_skill_shift",
                0xAA5A4A2A, 0x884A3A1A, 0xFFC8A07A, tooltipSink);
        drawActionButton(g, font, mouseX, mouseY, x, exitY(contentY, contentW), w, true,
                "screen.qihai.admin_panel.training_dummy.exit",
                0xAA6A2A2A, 0x885A1A1A, RED, tooltipSink);
        Component currentRoleLabel = Component.translatable("screen.qihai.admin_panel.training_dummy.current_role");
        int roleY = currentRoleY(contentY, contentW);
        g.drawString(font, currentRoleLabel, x, roleY, MUTED, false);
        if (AdminPanelDummyClient.matchesInfo(selectedDummyId)) {
            drawRoleIdLabel(g, font, parseRoleId(AdminPanelDummyClient.roleId()),
                    x + font.width(currentRoleLabel) + 6, roleY,
                    "screen.qihai.admin_panel.training_dummy.role.none");
        }
        renderShop(g, font, mc, contentX, contentY, contentW, contentH, mouseX, mouseY);
        renderAvatars(g, font, mc, contentX, contentY, contentW, contentH, mouseX, mouseY, tooltipSink);
    }

    private void renderClickControls(
            GuiGraphics g,
            Font font,
            int contentX,
            int contentY,
            int contentW,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        int x = rightX(contentX, contentW);
        int w = rightW(contentW);
        int intervalY = clickIntervalY(contentY, contentW);
        int btnW = clickIntervalBtnW();
        int modeW = clickModeW(contentW);
        int minusX = x;
        int valueX = minusX + btnW + 2;
        int valueW = Math.max(28, w - btnW * 2 - modeW - 8);
        int plusX = valueX + valueW + 2;
        int modeX = plusX + btnW + 4;
        drawActionButton(g, font, mouseX, mouseY, minusX, intervalY, btnW, true,
                "screen.qihai.admin_panel.training_dummy.click.interval_minus",
                0xAA3A4A5A, 0x882A3A4A, 0xFF7AA0C8, tooltipSink);
        boolean valueHover = mouseX >= valueX && mouseX < valueX + valueW
                && mouseY >= intervalY && mouseY < intervalY + APPLY_H;
        g.fill(valueX, intervalY, valueX + valueW, intervalY + APPLY_H, valueHover ? 0xAA3A4A5A : 0x882A3A4A);
        g.renderOutline(valueX, intervalY, valueW, APPLY_H, valueHover ? GOLD : BORDER);
        g.drawCenteredString(font, Component.translatable(
                        "screen.qihai.admin_panel.training_dummy.click.interval", dummyClickIntervalSec),
                valueX + valueW / 2, intervalY + Math.max(2, (APPLY_H - 8) / 2), TEXT);
        drawActionButton(g, font, mouseX, mouseY, plusX, intervalY, btnW, true,
                "screen.qihai.admin_panel.training_dummy.click.interval_plus",
                0xAA3A4A5A, 0x882A3A4A, 0xFF7AA0C8, tooltipSink);
        drawActionButton(g, font, mouseX, mouseY, modeX, intervalY, modeW, true,
                dummyClickRepeatMode
                        ? "screen.qihai.admin_panel.training_dummy.click.mode_repeat"
                        : "screen.qihai.admin_panel.training_dummy.click.mode_once",
                dummyClickRepeatMode ? 0xAA5A4A2A : 0xAA3A5A4A,
                dummyClickRepeatMode ? 0x884A3A1A : 0x882A4A3A,
                dummyClickRepeatMode ? 0xFFC8A07A : GREEN, tooltipSink);
        int clickY = clickY(contentY, contentW);
        int half = skillHalfW(contentW);
        drawActionButton(g, font, mouseX, mouseY, x, clickY, half, true,
                dummyLeftRepeating
                        ? "screen.qihai.admin_panel.training_dummy.click.left_stop"
                        : "screen.qihai.admin_panel.training_dummy.click.left",
                dummyLeftRepeating ? 0xAA6A3A3A : 0xAA3A4A6A,
                dummyLeftRepeating ? 0x885A2A2A : 0x882A3A52,
                dummyLeftRepeating ? RED : 0xFF7AA0C8, tooltipSink);
        drawActionButton(g, font, mouseX, mouseY, skillShiftX(contentX, contentW), clickY, half, true,
                dummyRightRepeating
                        ? "screen.qihai.admin_panel.training_dummy.click.right_stop"
                        : "screen.qihai.admin_panel.training_dummy.click.right",
                dummyRightRepeating ? 0xAA6A3A3A : 0xAA5A4A2A,
                dummyRightRepeating ? 0x885A2A2A : 0x884A3A1A,
                dummyRightRepeating ? RED : 0xFFC8A07A, tooltipSink);
    }

    private void renderDummyRolePicker(
            GuiGraphics g,
            Font font,
            List<RoleRow> visibleRoleRows,
            int selectedFaction,
            ResourceLocation selectedRoleId,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        int x = roleColX(contentX, contentW);
        int w = roleColW(contentW);
        if (selectedDummyId == null) {
            drawFittedCentered(g, font,
                    Component.translatable("screen.qihai.admin_panel.training_dummy.select"),
                    x, contentY + contentH / 2 - 6, w, 12, MUTED, mouseX, mouseY, tooltipSink);
            return;
        }
        int barY = roleBarY(contentY);
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.role")
                        .withStyle(ChatFormatting.BOLD),
                x, barY - 12, TEXT, false);
        renderFactionBar(g, font, selectedFaction, mouseX, mouseY, x, barY, w, tooltipSink);
        int listTop = roleListTop(contentY);
        int listH = roleListHeight(contentY, contentH);
        dummyRoleMaxScroll = Math.max(0, visibleRoleRows.size() * ROLE_ROW_H - listH);
        dummyRoleScroll = Mth.clamp(dummyRoleScroll, 0, dummyRoleMaxScroll);
        g.enableScissor(x, listTop, x + w, listTop + listH);
        int ry = listTop - dummyRoleScroll;
        for (int i = 0; i < visibleRoleRows.size(); i++) {
            RoleRow rr = visibleRoleRows.get(i);
            int rowY = ry + i * ROLE_ROW_H;
            if (rowY + ROLE_ROW_H < listTop || rowY > listTop + listH) {
                continue;
            }
            boolean selected = selectedRoleId != null && selectedRoleId.equals(rr.role().identifier());
            boolean hover = mouseX >= x && mouseX < x + w
                    && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                    && mouseY >= listTop && mouseY < listTop + listH;
            int roleColor = rr.role().color() | 0xFF000000;
            int rowBg = selected
                    ? blendColors(0xFF1A1008, roleColor, 0.40F)
                    : hover ? blendColors(0xFF1A1008, roleColor, 0.22F) : 0x221A1008;
            g.fill(x, rowY, x + w, rowY + ROLE_ROW_H - 2, rowBg);
            g.fill(x, rowY, x + 3, rowY + ROLE_ROW_H - 2, roleColor);
            drawFittedLeft(g, font, RoleUtils.getRoleName(rr.role()), x + 8, rowY + 6,
                    Math.max(12, w - SCROLL_W - 10), selected ? TEXT : 0xFFC8B898, false,
                    mouseX, mouseY, 10, tooltipSink);
        }
        g.disableScissor();
        renderScrollbar(g, x + w - SCROLL_W, listTop, listH, dummyRoleScroll, dummyRoleMaxScroll);
        boolean canApply = selectedRoleId != null;
        drawActionButton(g, font, mouseX, mouseY, x, applyY(contentY, contentH), w, canApply,
                "screen.qihai.admin_panel.training_dummy.apply_role", 0xAA3A6A3A, 0x882A5A42, GREEN, tooltipSink);
    }

    private void renderShop(
            GuiGraphics g,
            Font font,
            Minecraft mc,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            int mouseX,
            int mouseY) {
        int x = rightX(contentX, contentW);
        int w = rightW(contentW);
        int headerY = shopHeaderY(contentY, contentW);
        boolean hasInfo = AdminPanelDummyClient.matchesInfo(selectedDummyId);
        List<AdminPanelDummyInfoSyncS2CPayload.ShopItem> items =
                hasInfo ? AdminPanelDummyClient.shop() : List.of();
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.shop.coins",
                hasInfo ? AdminPanelDummyClient.coins() : 0), x, headerY, TEXT, false);
        int listTop = shopListTop(contentY, contentW);
        int listH = shopListHeight(mc, contentY, contentW, contentH);
        if (items.isEmpty()) {
            g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.shop.empty"),
                    x, listTop + 2, MUTED, false);
            dummyShopMaxScroll = 0;
            dummyShopScroll = 0;
            return;
        }
        dummyShopMaxScroll = Math.max(0, items.size() * ROLE_ROW_H - listH);
        dummyShopScroll = Mth.clamp(dummyShopScroll, 0, dummyShopMaxScroll);
        g.enableScissor(x, listTop, x + w, listTop + listH);
        int ry = listTop - dummyShopScroll;
        for (int i = 0; i < items.size(); i++) {
            AdminPanelDummyInfoSyncS2CPayload.ShopItem item = items.get(i);
            int rowY = ry + i * ROLE_ROW_H;
            if (rowY + ROLE_ROW_H < listTop || rowY > listTop + listH) {
                continue;
            }
            boolean hover = mouseX >= x && mouseX < x + w
                    && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                    && mouseY >= listTop && mouseY < listTop + listH;
            g.fill(x, rowY, x + w, rowY + ROLE_ROW_H - 2, hover ? 0xAA5A4020 : 0x221A1008);
            String name = item.displayName() == null || item.displayName().isBlank()
                    ? item.itemId() : item.displayName();
            g.drawString(font, Component.literal(name), x + 6, rowY + 6, TEXT, false);
            g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.shop.price",
                    item.price()), x + w - 52, rowY + 6, GOLD, false);
        }
        g.disableScissor();
        renderScrollbar(g, x + w - SCROLL_W, listTop, listH, dummyShopScroll, dummyShopMaxScroll);
    }

    private void renderAvatars(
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
        if (!showsShopAvatars()) {
            dummyAvatarMaxScroll = 0;
            dummyAvatarScroll = 0;
            return;
        }
        int x = rightX(contentX, contentW);
        int w = rightW(contentW);
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.avatar"),
                x, avatarHeaderY(mc, contentY, contentW, contentH), MUTED, false);
        List<PlayerInfo> targets = avatarTargets(mc);
        int listTop = avatarListTop(mc, contentY, contentW, contentH);
        int listH = avatarListHeight(mc, contentW);
        if (targets.isEmpty()) {
            g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.avatar.empty"),
                    x, listTop + 2, MUTED, false);
            dummyAvatarMaxScroll = 0;
            dummyAvatarScroll = 0;
            return;
        }
        int cols = avatarCols(contentW);
        int rowH = avatarRowH();
        int rows = (targets.size() + cols - 1) / cols;
        dummyAvatarMaxScroll = Math.max(0, rows * rowH - listH);
        dummyAvatarScroll = Mth.clamp(dummyAvatarScroll, 0, dummyAvatarMaxScroll);
        g.enableScissor(x, listTop, x + w, listTop + listH);
        for (int i = 0; i < targets.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int ax = x + col * (DUMMY_AVATAR + DUMMY_AVATAR_GAP);
            int ay = listTop - dummyAvatarScroll + row * rowH;
            if (ay + DUMMY_AVATAR < listTop || ay > listTop + listH) {
                continue;
            }
            PlayerInfo info = targets.get(i);
            ResourceLocation skin = info.getSkin() != null ? info.getSkin().texture() : TrainingDummySkin.TEXTURE;
            boolean hover = mouseX >= ax && mouseX < ax + DUMMY_AVATAR
                    && mouseY >= ay && mouseY < ay + DUMMY_AVATAR
                    && mouseY >= listTop && mouseY < listTop + listH;
            boolean pending = dummySwapperFirst != null && dummySwapperFirst.equals(info.getProfile().getId());
            g.fill(ax - 1, ay - 1, ax + DUMMY_AVATAR + 1, ay + DUMMY_AVATAR + 1,
                    pending ? 0xAA5A4020 : (hover ? 0x885A4020 : 0x221A1008));
            PlayerFaceRenderer.draw(g, skin, ax, ay, DUMMY_AVATAR);
            if (pending) {
                g.renderOutline(ax, ay, DUMMY_AVATAR, DUMMY_AVATAR, GOLD);
            }
            if (hover) {
                tooltipSink.accept(Component.literal(info.getProfile().getName()));
            }
        }
        g.disableScissor();
        renderScrollbar(g, x + w - SCROLL_W, listTop, listH, dummyAvatarScroll, dummyAvatarMaxScroll);
    }

    private boolean clickClickControls(
            double mouseX,
            double mouseY,
            int contentX,
            int contentY,
            int contentW,
            Runnable playClick) {
        int x = rightX(contentX, contentW);
        int w = rightW(contentW);
        int intervalY = clickIntervalY(contentY, contentW);
        int btnW = clickIntervalBtnW();
        int modeW = clickModeW(contentW);
        int minusX = x;
        int valueX = minusX + btnW + 2;
        int valueW = Math.max(28, w - btnW * 2 - modeW - 8);
        int plusX = valueX + valueW + 2;
        int modeX = plusX + btnW + 4;
        if (hitActionButton(mouseX, mouseY, minusX, intervalY, btnW)) {
            dummyClickIntervalSec = Math.max(1, dummyClickIntervalSec - 1);
            playClick.run();
            return true;
        }
        if (hitActionButton(mouseX, mouseY, plusX, intervalY, btnW)) {
            dummyClickIntervalSec = Math.min(60, dummyClickIntervalSec + 1);
            playClick.run();
            return true;
        }
        if (hitActionButton(mouseX, mouseY, modeX, intervalY, modeW)) {
            dummyClickRepeatMode = !dummyClickRepeatMode;
            playClick.run();
            return true;
        }
        int clickY = clickY(contentY, contentW);
        int half = skillHalfW(contentW);
        if (hitActionButton(mouseX, mouseY, x, clickY, half)) {
            sendDummyClick(false);
            playClick.run();
            return true;
        }
        if (hitActionButton(mouseX, mouseY, skillShiftX(contentX, contentW), clickY, half)) {
            sendDummyClick(true);
            playClick.run();
            return true;
        }
        return false;
    }

    private void sendDummyClick(boolean right) {
        if (selectedDummyId == null) {
            return;
        }
        byte action;
        if (dummyClickRepeatMode) {
            boolean active = right ? dummyRightRepeating : dummyLeftRepeating;
            if (active) {
                action = AdminPanelDummyClickC2SPayload.ACTION_STOP;
                if (right) {
                    dummyRightRepeating = false;
                } else {
                    dummyLeftRepeating = false;
                }
            } else {
                action = AdminPanelDummyClickC2SPayload.ACTION_START;
                if (right) {
                    dummyRightRepeating = true;
                } else {
                    dummyLeftRepeating = true;
                }
            }
        } else {
            action = AdminPanelDummyClickC2SPayload.ACTION_ONCE;
            if (right) {
                dummyRightRepeating = false;
            } else {
                dummyLeftRepeating = false;
            }
        }
        ClientPlayNetworking.send(new AdminPanelDummyClickC2SPayload(
                selectedDummyId, right, action, dummyClickIntervalSec));
    }

    private boolean clickShop(
            Minecraft mc,
            double mouseX,
            double mouseY,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            Runnable playClick) {
        if (!AdminPanelDummyClient.matchesInfo(selectedDummyId)) {
            return false;
        }
        List<AdminPanelDummyInfoSyncS2CPayload.ShopItem> items = AdminPanelDummyClient.shop();
        if (items.isEmpty()) {
            return false;
        }
        int x = rightX(contentX, contentW);
        int w = rightW(contentW);
        int listTop = shopListTop(contentY, contentW);
        int listH = shopListHeight(mc, contentY, contentW, contentH);
        int ry = listTop - dummyShopScroll;
        for (int i = 0; i < items.size(); i++) {
            int rowY = ry + i * ROLE_ROW_H;
            if (mouseX >= x && mouseX < x + w
                    && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                    && mouseY >= listTop && mouseY < listTop + listH) {
                ClientPlayNetworking.send(new AdminPanelDummyBuyShopC2SPayload(selectedDummyId, i));
                playClick.run();
                return true;
            }
        }
        return false;
    }

    private boolean clickAvatars(
            Minecraft mc,
            double mouseX,
            double mouseY,
            int contentX,
            int contentY,
            int contentW,
            int contentH,
            Runnable playClick) {
        if (!showsShopAvatars()) {
            return false;
        }
        List<PlayerInfo> targets = avatarTargets(mc);
        if (targets.isEmpty()) {
            return false;
        }
        int x = rightX(contentX, contentW);
        int listTop = avatarListTop(mc, contentY, contentW, contentH);
        int listH = avatarListHeight(mc, contentW);
        int cols = avatarCols(contentW);
        int rowH = avatarRowH();
        for (int i = 0; i < targets.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int ax = x + col * (DUMMY_AVATAR + DUMMY_AVATAR_GAP);
            int ay = listTop - dummyAvatarScroll + row * rowH;
            if (mouseX >= ax && mouseX < ax + DUMMY_AVATAR
                    && mouseY >= ay && mouseY < ay + DUMMY_AVATAR
                    && mouseY >= listTop && mouseY < listTop + listH) {
                UUID targetId = targets.get(i).getProfile().getId();
                dummySwapperFirst = dummySwapperFirst == null ? targetId : null;
                ClientPlayNetworking.send(new AdminPanelDummySelectAvatarC2SPayload(selectedDummyId, targetId));
                playClick.run();
                return true;
            }
        }
        return false;
    }

    private void drawSpawnToggle(
            GuiGraphics g,
            Font font,
            int contentX,
            int contentY,
            int contentW,
            int mouseX,
            int mouseY,
            Consumer<Component> tooltipSink) {
        int x = spawnToggleX(contentX, contentW);
        int y = spawnToggleY(contentY);
        int w = spawnToggleW();
        int h = SEARCH_H;
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, hover ? 0xAA5A4020 : 0x88503018);
        g.renderOutline(x, y, w, h, hover ? GOLD : BORDER);
        String key = dummySpawnFormOpen
                ? "screen.qihai.admin_panel.training_dummy.spawn_form.close"
                : "screen.qihai.admin_panel.training_dummy.spawn_form.open";
        drawFittedCentered(g, font, Component.translatable(key), x, y, w, h, TEXT, mouseX, mouseY, tooltipSink);
    }

    private static void drawNavButton(
            GuiGraphics g, Font font, int mouseX, int mouseY, int x, int y, int w, int h, String labelKey) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, hover ? 0xAA5A4020 : 0x88503018);
        g.renderOutline(x, y, w, h, hover ? GOLD : BORDER);
        g.drawCenteredString(font, Component.translatable(labelKey), x + w / 2, y + Math.max(2, (h - 8) / 2), TEXT);
    }

    private void refreshDummyScroll(int contentY, int contentH) {
        int listH = listHeight(contentY, contentH);
        dummyMaxScroll = Math.max(0, AdminPanelDummyClient.count() * ROW_H - listH);
        dummyScroll = Mth.clamp(dummyScroll, 0, dummyMaxScroll);
    }

    private void cycleHotbar(int delta) {
        int current = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                ? AdminPanelDummyClient.selectedSlot() : dummyInvPage;
        selectHotbar(Math.floorMod(current + delta, TrainingDummyEntity.HOTBAR_SIZE));
    }

    private void selectHotbar(int slot) {
        if (selectedDummyId == null) {
            return;
        }
        dummyInvPage = Mth.clamp(slot, 0, TrainingDummyEntity.HOTBAR_SIZE - 1);
        AdminPanelDummyClient.setSelectedSlot(dummyInvPage);
        ClientPlayNetworking.send(new AdminPanelDummySelectSlotC2SPayload(selectedDummyId, dummyInvPage));
    }

    private void requestDummyInfoRefresh(Minecraft mc) {
        if (selectedDummyId == null) {
            return;
        }
        if (mc != null && mc.level != null) {
            lastDummyInfoRefreshGameTime = mc.level.getGameTime();
        }
        ClientPlayNetworking.send(new AdminPanelDummyInfoRefreshC2SPayload(selectedDummyId));
    }

    private List<PlayerInfo> avatarTargets(Minecraft mc) {
        List<PlayerInfo> targets = new ArrayList<>();
        if (mc == null || mc.getConnection() == null || selectedDummyId == null) {
            return targets;
        }
        for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
            if (info == null || info.getProfile() == null) {
                continue;
            }
            UUID id = info.getProfile().getId();
            if (id == null || id.equals(selectedDummyId) || info.getGameMode() != GameType.ADVENTURE) {
                continue;
            }
            targets.add(info);
        }
        targets.sort(Comparator.comparing(
                info -> info.getProfile().getName() == null ? "" : info.getProfile().getName(),
                String.CASE_INSENSITIVE_ORDER));
        return targets;
    }

    private boolean showsShopAvatars() {
        return selectedDummyId != null
                && AdminPanelDummyClient.matchesInfo(selectedDummyId)
                && DummyShopAvatarRoles.usesShopAvatars(AdminPanelDummyClient.roleId());
    }

    private static ResourceLocation parseRoleId(String id) {
        return id == null || id.isBlank() ? null : ResourceLocation.tryParse(id);
    }

    private static int leftW(int contentW) {
        return (int) (contentW * 0.26F);
    }

    private static int rightX(int contentX, int contentW) {
        return contentX + leftW(contentW) + GAP;
    }

    private static int rightW(int contentW) {
        return (int) (contentW * 0.38F);
    }

    private static int roleColX(int contentX, int contentW) {
        return rightX(contentX, contentW) + rightW(contentW) + GAP;
    }

    private static int roleColW(int contentW) {
        return Math.max(1, contentW - leftW(contentW) - rightW(contentW) - GAP * 2);
    }

    private static int nameBoxY(int contentY) {
        return contentY + 4;
    }

    private static int spawnToggleW() {
        return 36;
    }

    private static int spawnToggleX(int contentX, int contentW) {
        return rightX(contentX, contentW) + rightW(contentW) - spawnToggleW();
    }

    private static int spawnToggleY(int contentY) {
        return contentY + 4;
    }

    private static int spawnButtonY(int contentY) {
        return nameBoxY(contentY) + SEARCH_H + SEARCH_GAP + 2;
    }

    private static int listTop(int contentY) {
        return contentY + 14;
    }

    private static int listHeight(int contentY, int contentH) {
        return Math.max(1, contentY + contentH - listTop(contentY));
    }

    private int infoTop(int contentY) {
        return dummySpawnFormOpen
                ? spawnButtonY(contentY) + APPLY_H + 8
                : spawnToggleY(contentY) + SEARCH_H + 8;
    }

    private static int navW() {
        return 14;
    }

    private static int slotSize(int contentW) {
        int avail = rightW(contentW) - navW() * 2 - 4;
        return Math.max(12, Math.min(INFO_SLOT, avail / TrainingDummyEntity.HOTBAR_SIZE));
    }

    private static int slotsX(int contentX, int contentW) {
        return rightX(contentX, contentW) + navW() + 2;
    }

    private static int nextX(int contentX, int contentW) {
        return slotsX(contentX, contentW) + slotSize(contentW) * TrainingDummyEntity.HOTBAR_SIZE + 2;
    }

    private int invRowY(int contentY) {
        return infoTop(contentY) + 14;
    }

    private int participateY(int contentY, int contentW) {
        return invRowY(contentY) + slotSize(contentW) + 14;
    }

    private int lockY(int contentY, int contentW) {
        return participateY(contentY, contentW) + APPLY_H + 4;
    }

    private int clickIntervalY(int contentY, int contentW) {
        return lockY(contentY, contentW) + APPLY_H + 4;
    }

    private int clickY(int contentY, int contentW) {
        return clickIntervalY(contentY, contentW) + APPLY_H + 4;
    }

    private int skillY(int contentY, int contentW) {
        return clickY(contentY, contentW) + APPLY_H + 4;
    }

    private static int skillHalfW(int contentW) {
        return (rightW(contentW) - 4) / 2;
    }

    private static int skillShiftX(int contentX, int contentW) {
        return rightX(contentX, contentW) + skillHalfW(contentW) + 4;
    }

    private int exitY(int contentY, int contentW) {
        return skillY(contentY, contentW) + APPLY_H + 4;
    }

    private static int clickIntervalBtnW() {
        return 18;
    }

    private static int clickModeW(int contentW) {
        return Math.max(40, rightW(contentW) - clickIntervalBtnW() * 2 - 56);
    }

    private int currentRoleY(int contentY, int contentW) {
        return exitY(contentY, contentW) + APPLY_H + 6;
    }

    private int shopHeaderY(int contentY, int contentW) {
        return currentRoleY(contentY, contentW) + 12;
    }

    private int shopListTop(int contentY, int contentW) {
        return shopHeaderY(contentY, contentW) + 12;
    }

    private int shopListHeight(Minecraft mc, int contentY, int contentW, int contentH) {
        int size = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                ? AdminPanelDummyClient.shop().size() : 0;
        int avatarBlock = showsShopAvatars()
                ? 6 + 12 + Math.max(12, avatarListHeightFixed(mc, contentW)) : 0;
        int available = contentY + contentH - shopListTop(contentY, contentW) - avatarBlock;
        if (size <= 0) {
            return Math.max(12, Math.min(available, 12));
        }
        return Math.max(ROLE_ROW_H, available);
    }

    private static int roleBarY(int contentY) {
        return contentY + 16;
    }

    private static int roleListTop(int contentY) {
        return roleBarY(contentY) + FACTION_H + 16;
    }

    private static int applyY(int contentY, int contentH) {
        return contentY + contentH - APPLY_H;
    }

    private static int roleListHeight(int contentY, int contentH) {
        return Math.max(1, applyY(contentY, contentH) - 6 - roleListTop(contentY));
    }

    private int avatarHeaderY(Minecraft mc, int contentY, int contentW, int contentH) {
        return shopListTop(contentY, contentW) + shopListHeight(mc, contentY, contentW, contentH) + 6;
    }

    private int avatarListTop(Minecraft mc, int contentY, int contentW, int contentH) {
        if (!showsShopAvatars()) {
            return shopListTop(contentY, contentW) + shopListHeight(mc, contentY, contentW, contentH);
        }
        return avatarHeaderY(mc, contentY, contentW, contentH) + 12;
    }

    private static int avatarCols(int contentW) {
        return Math.max(1, (rightW(contentW) - 2) / (DUMMY_AVATAR + DUMMY_AVATAR_GAP));
    }

    private static int avatarRowH() {
        return DUMMY_AVATAR + DUMMY_AVATAR_GAP;
    }

    private int avatarListHeightFixed(Minecraft mc, int contentW) {
        int size = avatarTargets(mc).size();
        if (size <= 0) {
            return 12;
        }
        int rows = (size + avatarCols(contentW) - 1) / avatarCols(contentW);
        return Math.min(avatarRowH() * 2, rows * avatarRowH());
    }

    private int avatarListHeight(Minecraft mc, int contentW) {
        return showsShopAvatars() ? avatarListHeightFixed(mc, contentW) : 0;
    }

    private boolean hitNav(double mouseX, double mouseY, int x, int contentY, int contentW) {
        int y = invRowY(contentY);
        int w = navW();
        int h = Math.max(navW(), slotSize(contentW));
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private boolean hitInvRow(double mouseX, double mouseY, int contentX, int contentY, int contentW) {
        int y = invRowY(contentY);
        int h = slotSize(contentW) + 12;
        int rx = rightX(contentX, contentW);
        return mouseX >= rx && mouseX < rx + rightW(contentW) && mouseY >= y && mouseY < y + h;
    }

    private static boolean hitSpawnToggle(
            double mouseX, double mouseY, int contentX, int contentY, int contentW) {
        int x = spawnToggleX(contentX, contentW);
        int y = spawnToggleY(contentY);
        return mouseX >= x && mouseX < x + spawnToggleW() && mouseY >= y && mouseY < y + SEARCH_H;
    }
}
