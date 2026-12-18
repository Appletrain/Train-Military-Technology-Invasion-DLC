package io.qihai.client.screen;

import io.qihai.client.admin.AdminPanelAuthClient;
import io.qihai.client.admin.AdminPanelHistoryClient;
import io.qihai.client.admin.AdminPanelPrebookClient;
import io.qihai.client.admin.AdminPanelRoleClient;
import io.qihai.content.admin.AdminPanelAccess;
import io.qihai.network.AdminPanelAuthToggleC2SPayload;
import io.qihai.network.AdminPanelChangeRoleC2SPayload;
import io.qihai.network.AdminPanelGiveModifierC2SPayload;
import io.qihai.network.AdminPanelPrebookRefreshC2SPayload;
import io.qihai.network.AdminPanelPrebookSetC2SPayload;
import io.qihai.network.AdminPanelReapplyC2SPayload;
import io.qihai.network.AdminPanelRoleRefreshC2SPayload;
import io.qihai.network.AdminPanelUndoC2SPayload;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.client.util.PinYinUtils;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.noellesroles.utils.RoleUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static io.qihai.client.screen.AdminPanelRenderWidgets.*;

/**
 * 管理面板：玩家授权、实时状态检查、局内/局外身份与修饰符配置、对局计时控制、小黑屋与训练假人。
 */
public class AdminPanelScreen extends Screen {

    private enum Category {
        PLAYERS("screen.qihai.admin_panel.category.players", 0xFF5EB7D8),
        INFO("screen.qihai.admin_panel.category.info", 0xFFD4883A),
        ROLES("screen.qihai.admin_panel.category.roles", 0xFFCCAA22),
        IN_GAME("screen.qihai.admin_panel.category.in_game", 0xFFE06B65),
        PREBOOK("screen.qihai.admin_panel.category.prebook", 0xFF88CC66),
        DARK_ROOM("screen.qihai.admin_panel.category.dark_room", 0xFF6B5B8A),
        TRAINING_DUMMY("screen.qihai.admin_panel.category.training_dummy", 0xFFC4A574);

        final String labelKey;
        final int color;

        Category(String labelKey, int color) {
            this.labelKey = labelKey;
            this.color = color;
        }
    }

    private int selectedCatIdx = 0;
    private final int[] tabX = new int[Category.values().length];
    private final int[] tabW = new int[Category.values().length];

    private int panelX, panelY, panelW, panelH;
    private int contentX, contentY, contentW, contentH;
    private int tabBarY;
    private int auditX;
    private int auditW;
    private Component hoveredTooltip;
    private final Consumer<Component> tooltipSink = t -> hoveredTooltip = t;

    private final AdminPanelAuditSidebar auditSidebar = new AdminPanelAuditSidebar();
    private final AdminPanelInfoTab infoTab = new AdminPanelInfoTab();
    private final AdminPanelDarkRoomTab darkRoomTab = new AdminPanelDarkRoomTab();
    private final AdminPanelDummyTab dummyTab = new AdminPanelDummyTab();

    private final List<PlayerRow> rows = new ArrayList<>();
    private final List<PlayerRow> visiblePlayerRows = new ArrayList<>();
    private final List<RoleRow> roleRows = new ArrayList<>();
    private final List<RoleRow> visibleRoleRows = new ArrayList<>();
    private final List<SREModifier> modifierRows = new ArrayList<>();
    private final List<SREModifier> visibleModifiers = new ArrayList<>();
    private final float[] hoverAnims = new float[128];
    private int scrollOffset;
    private int maxScroll;
    private int rolePlayerScroll;
    private int rolePlayerMaxScroll;
    private int roleListScroll;
    private int roleListMaxScroll;

    private String selectedPlayerName;
    private ResourceLocation selectedRoleId;
    private long lastRoleRefreshGameTime = -1L;
    private long lastPrebookRefreshGameTime = -1L;
    private int selectedFaction;
    private boolean prebookModifiers;
    private ResourceLocation selectedModifierId;
    private String roleSearch = "";
    private String playerSearch = "";
    private EditBox roleSearchBox;
    private EditBox playerSearchBox;

    public AdminPanelScreen() {
        super(Component.translatable("screen.qihai.admin_panel.title")
                .withStyle(ChatFormatting.BOLD));
    }

    @Override
    protected void init() {
        super.init();
        computeLayout();
        refreshPlayers();
        refreshRoleCatalog();
        refreshModifierCatalog();
        initRoleSearch();
        initPlayerSearch();
        addRenderableWidget(dummyTab.initNameBox(font, contentX, contentY, contentW));
        syncWidgets();
    }

    private void initPlayerSearch() {
        int leftW = (int) (contentW * 0.42F);
        playerSearchBox = new EditBox(font, contentX, contentY, leftW, SEARCH_H,
                Component.translatable("screen.qihai.admin_panel.roles.player_search"));
        playerSearchBox.setMaxLength(32);
        playerSearchBox.setValue(playerSearch);
        playerSearchBox.setHint(Component.translatable("screen.qihai.admin_panel.roles.player_search")
                .withStyle(ChatFormatting.DARK_GRAY));
        playerSearchBox.setResponder(text -> {
            playerSearch = text;
            rolePlayerScroll = 0;
            infoTab.resetPlayerScroll();
            scrollOffset = 0;
            darkRoomTab.resetScroll();
            applyPlayerFilter();
        });
        layoutPlayerSearchBox();
        addRenderableWidget(playerSearchBox);
    }

    private void initRoleSearch() {
        roleSearchBox = new EditBox(font, roleColumnX(), contentY, roleColumnW(), SEARCH_H,
                Component.translatable("screen.qihai.admin_panel.roles.search"));
        roleSearchBox.setMaxLength(32);
        roleSearchBox.setValue(roleSearch);
        roleSearchBox.setHint(Component.translatable("screen.qihai.admin_panel.roles.search")
                .withStyle(ChatFormatting.DARK_GRAY));
        roleSearchBox.setResponder(text -> {
            roleSearch = text;
            roleListScroll = 0;
            applyRoleFilter();
            applyModifierFilter();
        });
        roleSearchBox.setVisible(isRolePickerTab());
        addRenderableWidget(roleSearchBox);
    }

    private boolean isPlayersTab() {
        return selectedCatIdx == Category.PLAYERS.ordinal();
    }

    private boolean isRolePickerTab() {
        return selectedCatIdx == Category.ROLES.ordinal()
                || selectedCatIdx == Category.PREBOOK.ordinal();
    }

    private boolean isPrebookTab() {
        return selectedCatIdx == Category.PREBOOK.ordinal();
    }

    private boolean isInfoTab() {
        return selectedCatIdx == Category.INFO.ordinal();
    }

    private boolean isDarkRoomTab() {
        return selectedCatIdx == Category.DARK_ROOM.ordinal();
    }

    private boolean isInGameTab() {
        return selectedCatIdx == Category.IN_GAME.ordinal();
    }

    private boolean isTrainingDummyTab() {
        return selectedCatIdx == Category.TRAINING_DUMMY.ordinal();
    }

    private boolean showsPlayerSearch() {
        return isRolePickerTab() || isInfoTab() || isPlayersTab() || isDarkRoomTab();
    }

    private void syncWidgets() {
        layoutPlayerSearchBox();
        layoutRoleSearchBox();
        dummyTab.layoutNameBox(isTrainingDummyTab(), contentX, contentY, contentW);
    }

    private void layoutPlayerSearchBox() {
        if (playerSearchBox == null) {
            return;
        }
        boolean show = showsPlayerSearch();
        playerSearchBox.setVisible(show);
        if (!show) {
            playerSearchBox.setFocused(false);
            return;
        }
        int w;
        if (isInfoTab()) {
            w = AdminPanelInfoTab.leftW(contentW);
        } else if (isPlayersTab() || isDarkRoomTab()) {
            w = contentW;
        } else {
            w = (int) (contentW * 0.42F);
        }
        int boxW = Math.max(40, w);
        playerSearchBox.setX(contentX);
        playerSearchBox.setY(contentY);
        playerSearchBox.setWidth(boxW);
        String fullHint = Component.translatable("screen.qihai.admin_panel.roles.player_search").getString();
        String clippedHint = font != null ? font.plainSubstrByWidth(fullHint, Math.max(16, boxW - 10)) : fullHint;
        playerSearchBox.setHint(Component.literal(clippedHint).withStyle(ChatFormatting.DARK_GRAY));
    }

    private void layoutRoleSearchBox() {
        if (roleSearchBox == null) {
            return;
        }
        boolean show = isRolePickerTab();
        roleSearchBox.setVisible(show);
        if (!show) {
            roleSearchBox.setFocused(false);
            return;
        }
        roleSearchBox.setX(roleColumnX());
        roleSearchBox.setY(contentY);
        roleSearchBox.setWidth(Math.max(40, roleColumnW()));
    }

    private void computeLayout() {
        AdminPanelLayout.PanelGeometry geom = AdminPanelLayout.computePanelGeometry(
                width, height, isInfoTab(), auditSidebar.canView(), auditSidebar.isCollapsed());
        panelX = geom.panelX();
        panelY = geom.panelY();
        panelW = geom.panelW();
        panelH = geom.panelH();
        tabBarY = geom.tabBarY();
        contentX = geom.contentX();
        contentY = geom.contentY();
        contentW = geom.contentW();
        contentH = geom.contentH();
        auditX = geom.auditX();
        auditW = geom.auditW();
        computeTabBounds();
        syncWidgets();
    }

    private void computeTabBounds() {
        if (font == null) {
            return;
        }
        Category[] cats = Category.values();
        int[] ideal = new int[cats.length];
        for (int i = 0; i < cats.length; i++) {
            ideal[i] = font.width(Component.translatable(cats[i].labelKey)) + 14;
        }
        int gap = AdminPanelLayout.tabGapFor(panelW, ideal, TAB_GAP);
        int[] widths = AdminPanelLayout.distributeWidths(panelW, gap, ideal, false);
        int x = panelX;
        for (int i = 0; i < cats.length; i++) {
            tabX[i] = x;
            tabW[i] = widths[i];
            x += widths[i] + gap;
        }
    }

    private void refreshPlayers() {
        rows.clear();
        if (minecraft == null || minecraft.getConnection() == null) {
            return;
        }
        for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers()) {
            String name = info.getProfile().getName();
            ResourceLocation skin = info.getSkin() != null
                    ? info.getSkin().texture()
                    : DefaultPlayerSkin.get(info.getProfile().getId()).texture();
            rows.add(new PlayerRow(name, skin, AdminPanelAuthClient.isSuperAdmin(name)));
        }
        rows.sort(Comparator
                .comparing((PlayerRow r) -> !r.owner())
                .thenComparing(PlayerRow::name, String.CASE_INSENSITIVE_ORDER));
        applyPlayerFilter();
        if (selectedPlayerName != null
                && rows.stream().noneMatch(r -> r.name().equals(selectedPlayerName))) {
            selectedPlayerName = null;
        }
    }

    private void refreshRoleCatalog() {
        roleRows.clear();
        if (hiddenRole(selectedRoleId)) selectedRoleId = null;
        for (SRERole role : TMMRoles.ROLES.values()) {
            if (role == null) {
                continue;
            }
            // 暂时隐藏的未完工角色：未开 experimental 时不进管理面板目录
            if (hiddenRole(role.identifier())) {
                continue;
            }
            roleRows.add(new RoleRow(role));
        }
        roleRows.sort(Comparator.comparing(
                r -> RoleUtils.getRoleName(r.role()).getString(),
                String.CASE_INSENSITIVE_ORDER));
        applyRoleFilter();
    }

    private static boolean hiddenRole(ResourceLocation id) {
        return io.qihai.QihaiFeatureFlags.hideInCatalog(id, AdminPanelAuthClient.isSelfAuthorized());
    }

    private void refreshModifierCatalog() {
        modifierRows.clear();
        modifierRows.addAll(HMLModifiers.MODIFIERS);
        modifierRows.sort(Comparator.comparing(
                m -> m.getName().getString(),
                String.CASE_INSENSITIVE_ORDER));
        applyModifierFilter();
    }

    private void applyModifierFilter() {
        visibleModifiers.clear();
        for (SREModifier modifier : modifierRows) {
            if (modifier != null && matchesModifierSearch(modifier)) {
                visibleModifiers.add(modifier);
            }
        }
        if (prebookModifiers) {
            roleListMaxScroll = Math.max(0, visibleModifiers.size() * ROLE_ROW_H - roleListHeight());
            roleListScroll = Mth.clamp(roleListScroll, 0, roleListMaxScroll);
        }
    }

    private boolean matchesModifierSearch(SREModifier modifier) {
        if (roleSearch == null || roleSearch.isBlank()) {
            return true;
        }
        String query = roleSearch.toLowerCase(Locale.ROOT).replace(" ", "");
        String name = modifier.getName().getString();
        return name.toLowerCase(Locale.ROOT).contains(query)
                || modifier.identifier().toString().toLowerCase(Locale.ROOT).contains(query)
                || PinYinUtils.contains(query, name)
                || roleInitials(name).contains(query);
    }

    private boolean matchesPlayerSearch(String name) {
        String query = playerSearch == null ? "" : playerSearch.toLowerCase(Locale.ROOT).trim();
        if (query.isEmpty() || name == null) {
            return query.isEmpty();
        }
        return name.toLowerCase(Locale.ROOT).contains(query)
                || PinYinUtils.contains(query, name);
    }

    private void applyPlayerFilter() {
        visiblePlayerRows.clear();
        for (PlayerRow row : rows) {
            if (matchesPlayerSearch(row.name())) {
                visiblePlayerRows.add(row);
            }
        }
        int pickerH = playerListHeight();
        rolePlayerMaxScroll = Math.max(0, visiblePlayerRows.size() * ROW_H - pickerH);
        rolePlayerScroll = Mth.clamp(rolePlayerScroll, 0, rolePlayerMaxScroll);
        infoTab.updatePlayerScrollBounds(visiblePlayerRows.size(), contentH);
        int authH = authListHeight();
        maxScroll = Math.max(0, visiblePlayerRows.size() * ROW_H - authH);
        scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll);
        darkRoomTab.refreshLists(rows, this::matchesPlayerSearch, contentY, contentH);
    }

    private void applyRoleFilter() {
        visibleRoleRows.clear();
        for (RoleRow row : roleRows) {
            if (matchesRoleSearch(row.role())) {
                visibleRoleRows.add(row);
            }
        }
        int listH = roleListHeight();
        roleListMaxScroll = Math.max(0, visibleRoleRows.size() * ROLE_ROW_H - listH);
        roleListScroll = Mth.clamp(roleListScroll, 0, roleListMaxScroll);
    }

    private boolean matchesRoleSearch(SRERole role) {
        if (!matchesFaction(role, selectedFaction)) {
            return false;
        }
        if (roleSearch == null || roleSearch.isBlank()) {
            return true;
        }
        String query = roleSearch.toLowerCase(Locale.ROOT).replace(" ", "");
        String name = RoleUtils.getRoleName(role).getString();
        return name.toLowerCase(Locale.ROOT).contains(query)
                || role.identifier().toString().toLowerCase(Locale.ROOT).contains(query)
                || PinYinUtils.contains(query, name)
                || roleInitials(name).contains(query);
    }

    private static String roleInitials(String name) {
        StringBuilder initials = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            String syllable = PinYinUtils.toSearchablePinyin(name.substring(i, i + 1)).toLowerCase(Locale.ROOT);
            if (!syllable.isEmpty()) {
                initials.append(syllable.charAt(0));
            }
        }
        return initials.toString();
    }

    private int roleColumnX() {
        return contentX + (int) (contentW * 0.42F) + GAP;
    }

    private int roleColumnW() {
        return contentW - (int) (contentW * 0.42F) - GAP;
    }

    private int playerListTop() {
        return contentY + SEARCH_H + SEARCH_GAP;
    }

    private int playerListHeight() {
        int listH = contentH - APPLY_H - 6;
        return Math.max(1, listH - SEARCH_H - SEARCH_GAP);
    }

    private int authListTop() {
        return contentY + SEARCH_H + SEARCH_GAP;
    }

    private int authListHeight() {
        return Math.max(1, contentH - SEARCH_H - SEARCH_GAP);
    }

    private int pickerBottom() {
        return contentY + contentH - APPLY_H - 6;
    }

    private int kindBarY() {
        return playerListTop();
    }

    private boolean pickingModifiers() {
        return isRolePickerTab() && prebookModifiers;
    }

    private int factionBarY() {
        return isRolePickerTab() ? kindBarY() + FACTION_H + SEARCH_GAP : playerListTop();
    }

    private int roleListTop() {
        return pickingModifiers()
                ? kindBarY() + FACTION_H + SEARCH_GAP
                : factionBarY() + FACTION_H + SEARCH_GAP;
    }

    private int roleListHeight() {
        return Math.max(1, pickerBottom() - roleListTop());
    }

    @Override
    public void tick() {
        super.tick();
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        long gt = minecraft.level.getGameTime();
        if (gt % 20L == 0L) {
            refreshPlayers();
        }
        if ((selectedCatIdx == Category.ROLES.ordinal() || isInfoTab())
                && (lastRoleRefreshGameTime < 0 || gt - lastRoleRefreshGameTime >= 40L)) {
            lastRoleRefreshGameTime = gt;
            ClientPlayNetworking.send(new AdminPanelRoleRefreshC2SPayload());
        }
        if (selectedCatIdx == Category.PREBOOK.ordinal()
                && (lastPrebookRefreshGameTime < 0 || gt - lastPrebookRefreshGameTime >= 40L)) {
            lastPrebookRefreshGameTime = gt;
            ClientPlayNetworking.send(new AdminPanelPrebookRefreshC2SPayload());
        }
        if (isInfoTab()) {
            infoTab.tick(minecraft, gt, selectedPlayerName);
        }
        if (isTrainingDummyTab()) {
            dummyTab.tick(minecraft, gt);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hoveredTooltip = null;
        syncWidgets();
        super.render(g, mouseX, mouseY, partialTick);
        renderTabBar(g, mouseX, mouseY);
        renderBanner(g, mouseX, mouseY);
        if (isPlayersTab()) {
            renderPlayerAuthList(g, mouseX, mouseY);
        } else if (isInfoTab()) {
            infoTab.render(g, font, rows, visiblePlayerRows, selectedPlayerName,
                    contentX, contentY, contentW, contentH, mouseX, mouseY, tooltipSink);
        } else if (isRolePickerTab()) {
            renderRoleChangePage(g, mouseX, mouseY);
        } else if (isInGameTab()) {
            AdminPanelInGameTab.render(g, font, minecraft,
                    contentX, contentY, contentW, contentH, mouseX, mouseY, tooltipSink);
        } else if (isDarkRoomTab()) {
            darkRoomTab.render(g, font, playerSearch,
                    contentX, contentY, contentW, contentH, mouseX, mouseY, tooltipSink);
        } else if (isTrainingDummyTab()) {
            dummyTab.render(g, font, minecraft, visibleRoleRows, selectedFaction, selectedRoleId,
                    contentX, contentY, contentW, contentH, mouseX, mouseY, tooltipSink);
        }
        if (auditSidebar.isExpanded()) {
            auditSidebar.renderColumn(g, font, auditX, auditW, contentY, contentH, mouseX, mouseY, tooltipSink);
        }
        g.drawCenteredString(font, title, width / 2, Math.max(2, tabBarY - 14), GOLD);
        if (hoveredTooltip != null) {
            g.renderTooltip(font, hoveredTooltip, mouseX, mouseY);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.fillGradient(panelX, panelY, panelX + panelW, panelY + panelH, BG_TOP, BG_BOTTOM);
        g.renderOutline(panelX, panelY, panelW, panelH, BORDER);
        g.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + 2, 0x33FFE8C0);
    }

    private void renderBanner(GuiGraphics g, int mouseX, int mouseY) {
        Category cat = Category.values()[selectedCatIdx];
        int titleMaxW = auditSidebar.canView()
                ? Math.max(40, auditSidebar.toggleX(panelX, panelW) - contentX - 6)
                : Math.max(40, panelX + panelW - PANEL_PAD - contentX);
        drawFittedLeft(g, font, Component.translatable(cat.labelKey).withStyle(ChatFormatting.BOLD),
                contentX, panelY + 8, titleMaxW, cat.color, false, mouseX, mouseY, 10, tooltipSink);
        if (auditSidebar.canView()) {
            auditSidebar.drawToggleButton(g, font, panelX, panelY, panelW, mouseX, mouseY, tooltipSink);
        }
        if (selectedCatIdx == Category.ROLES.ordinal() && !AdminPanelRoleClient.isGameRunning()) {
            return;
        }
        if (isInGameTab() && !AdminPanelInGameTab.isMatchRunning(minecraft)) {
            return;
        }
        if (isPrebookTab() && AdminPanelPrebookClient.isGameRunning()) {
            return;
        }
        String hintKey = switch (cat) {
            case ROLES -> "screen.qihai.admin_panel.hint.roles";
            case IN_GAME -> "screen.qihai.admin_panel.hint.in_game";
            case PREBOOK -> "screen.qihai.admin_panel.hint.prebook";
            case PLAYERS -> "screen.qihai.admin_panel.hint.players";
            case INFO -> "screen.qihai.admin_panel.hint.info";
            case DARK_ROOM -> "screen.qihai.admin_panel.hint.dark_room";
            case TRAINING_DUMMY -> "screen.qihai.admin_panel.hint.training_dummy";
        };
        int subtitleMaxW = Math.max(40, panelX + panelW - PANEL_PAD - contentX);
        drawFittedLeft(g, font, Component.translatable(hintKey),
                contentX, panelY + 18, subtitleMaxW, MUTED, false, mouseX, mouseY, 10, tooltipSink);
    }

    private void renderTabBar(GuiGraphics g, int mouseX, int mouseY) {
        computeTabBounds();
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category cat = cats[i];
            Component label = Component.translatable(cat.labelKey);
            int x = tabX[i];
            int w = tabW[i];
            boolean selected = i == selectedCatIdx;
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= tabBarY && mouseY < tabBarY + TAB_BAR_H;
            int bg = selected
                    ? blendColors(0xFF1A1008, cat.color, 0.55F)
                    : hover ? blendColors(0xFF1A1008, cat.color, 0.25F) : 0xCC1A1008;
            g.fill(x, tabBarY, x + w, tabBarY + TAB_BAR_H, bg);
            g.renderOutline(x, tabBarY, w, TAB_BAR_H, selected || hover ? GOLD : BORDER);
            drawFittedCentered(g, font, label, x, tabBarY, w, TAB_BAR_H,
                    selected ? TEXT : MUTED, mouseX, mouseY, tooltipSink);
        }
    }

    private void renderPlayerAuthList(GuiGraphics g, int mouseX, int mouseY) {
        int listTop = authListTop();
        int listH = authListHeight();
        g.enableScissor(contentX, listTop, contentX + contentW, listTop + listH);
        int y = listTop - scrollOffset;
        for (int i = 0; i < visiblePlayerRows.size(); i++) {
            PlayerRow row = visiblePlayerRows.get(i);
            int rowY = y + i * ROW_H;
            if (rowY + ROW_H < listTop || rowY > listTop + listH) {
                continue;
            }
            boolean hover = mouseX >= contentX && mouseX < contentX + contentW
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= listTop && mouseY < listTop + listH;
            float anim = updateHover(i, hover);
            int rowBg = blendColors(0x001A1008, 0x22FFFFFF, anim);
            if (AdminPanelAuthClient.isAuthorized(row.name())) {
                rowBg = blendColors(rowBg, 0x332A5A42, 0.55F);
            }
            g.fill(contentX, rowY, contentX + contentW, rowY + ROW_H - 4, rowBg);
            g.fill(contentX, rowY + ROW_H - 5, contentX + contentW, rowY + ROW_H - 4, 0x20FFFFFF);

            int faceX = contentX + 6;
            int faceY = rowY + (ROW_H - 4 - FACE) / 2;
            PlayerFaceRenderer.draw(g, row.skin(), faceX, faceY, FACE);

            int nameX = faceX + FACE + 8;
            int toggleX = contentX + contentW - TOGGLE_W - 6;
            int textMaxW = Math.max(20, toggleX - nameX - 6);
            drawFittedLeft(g, font, Component.literal(row.name()), nameX, rowY + 8, textMaxW, TEXT, false,
                    mouseX, mouseY, 10, tooltipSink);
            Component status = AdminPanelAccess.isForcedOwnerName(row.name()) || row.owner()
                    ? Component.translatable("screen.qihai.admin_panel.status.owner").withStyle(ChatFormatting.GOLD)
                    : AdminPanelAuthClient.isAuthorized(row.name())
                    ? Component.translatable("screen.qihai.admin_panel.status.allowed").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("screen.qihai.admin_panel.status.denied").withStyle(ChatFormatting.RED);
            drawFittedLeft(g, font, status, nameX, rowY + 20, textMaxW, MUTED, false, mouseX, mouseY, 10, tooltipSink);
            drawToggle(g, row, rowY, mouseX, mouseY);
        }
        g.disableScissor();
        renderScrollbar(g, contentX + contentW + 2, listTop, listH, scrollOffset, maxScroll);
        if (rows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.empty"),
                    contentX + contentW / 2, listTop + listH / 2, MUTED);
        } else if (visiblePlayerRows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.roles.player_search.empty"),
                    contentX + contentW / 2, listTop + listH / 2, MUTED);
        }
    }

    private void drawToggle(GuiGraphics g, PlayerRow row, int rowY, int mouseX, int mouseY) {
        int tx = contentX + contentW - TOGGLE_W - 6;
        int ty = rowY + (ROW_H - 4 - TOGGLE_H) / 2;
        boolean allowed = AdminPanelAuthClient.isAuthorized(row.name())
                || AdminPanelAccess.isForcedOwnerName(row.name());
        // 强制所有者锁定；其余白名单可由最高管理开关
        boolean canToggle = AdminPanelAuthClient.isSelfSuperAdmin()
                && !AdminPanelAccess.isForcedOwnerName(row.name());
        boolean hover = canToggle && mouseX >= tx && mouseX < tx + TOGGLE_W
                && mouseY >= ty && mouseY < ty + TOGGLE_H;
        int bg = !canToggle ? 0x66443322
                : (allowed ? (hover ? 0xAA2A6A3A : 0x882A5A42) : (hover ? 0xAA6A2A2A : 0x885A2A2A));
        int border = !canToggle ? MUTED : (hover ? GOLD : (allowed ? GREEN : RED));
        g.fill(tx, ty, tx + TOGGLE_W, ty + TOGGLE_H, bg);
        g.renderOutline(tx, ty, TOGGLE_W, TOGGLE_H, border);
        Component label = !canToggle
                ? Component.translatable("screen.qihai.admin_panel.toggle.locked")
                : allowed
                ? Component.translatable("screen.qihai.admin_panel.toggle.on")
                : Component.translatable("screen.qihai.admin_panel.toggle.off");
        drawFittedCentered(g, font, label, tx, ty, TOGGLE_W, TOGGLE_H,
                !canToggle ? MUTED : TEXT, mouseX, mouseY, tooltipSink);
    }

    private void renderRoleChangePage(GuiGraphics g, int mouseX, int mouseY) {
        int leftW = (int) (contentW * 0.42F);
        int rightX = contentX + leftW + GAP;
        int rightW = contentW - leftW - GAP;

        if (isPrebookTab()) {
            if (AdminPanelPrebookClient.isGameRunning()) {
                drawFittedCentered(g, font,
                        Component.translatable("screen.qihai.admin_panel.prebook.in_game"),
                        contentX, panelY + 16, contentW, 12, RED, mouseX, mouseY, tooltipSink);
            }
        } else if (!AdminPanelRoleClient.isGameRunning()) {
            drawFittedCentered(g, font,
                    Component.translatable("screen.qihai.admin_panel.roles.not_in_game"),
                    contentX, panelY + 16, contentW, 12, RED, mouseX, mouseY, tooltipSink);
        }

        int playerTop = playerListTop();
        int playerH = playerListHeight();
        g.enableScissor(contentX, playerTop, contentX + leftW, playerTop + playerH);
        int y = playerTop - rolePlayerScroll;
        for (int i = 0; i < visiblePlayerRows.size(); i++) {
            PlayerRow row = visiblePlayerRows.get(i);
            int rowY = y + i * ROW_H;
            if (rowY + ROW_H < playerTop || rowY > playerTop + playerH) {
                continue;
            }
            boolean selected = row.name().equals(selectedPlayerName);
            boolean hover = mouseX >= contentX && mouseX < contentX + leftW
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= playerTop && mouseY < playerTop + playerH;
            float anim = updateHover(i, hover || selected);
            int rowBg = selected
                    ? blendColors(0xFF1A1008, 0xFFC9A84C, 0.32F)
                    : blendColors(0x001A1008, 0x22FFFFFF, anim);
            g.fill(contentX, rowY, contentX + leftW, rowY + ROW_H - 4, rowBg);
            g.renderOutline(contentX, rowY, leftW, ROW_H - 4, selected || hover ? GOLD : 0xFF5A4530);

            int faceX = contentX + 4;
            int faceY = rowY + (ROW_H - 4 - FACE) / 2;
            PlayerFaceRenderer.draw(g, row.skin(), faceX, faceY, FACE);
            int nameX = faceX + FACE + 6;
            int rowTextMaxW = Math.max(16, contentX + leftW - SCROLL_W - 4 - nameX);
            drawFittedLeft(g, font, Component.literal(row.name()), nameX, rowY + 6, rowTextMaxW, TEXT, false,
                    mouseX, mouseY, 10, tooltipSink);
            if (isPrebookTab() && prebookModifiers) {
                drawPrebookModifierLabel(g, row.name(), nameX, rowY + 18, rowTextMaxW, mouseX, mouseY);
            } else if (isPrebookTab()) {
                drawRoleIdLabel(g, font, AdminPanelPrebookClient.getBookedRoleId(row.name()), nameX, rowY + 18,
                        "screen.qihai.admin_panel.prebook.none", rowTextMaxW, mouseX, mouseY, tooltipSink);
            } else {
                drawCurrentRoleLabel(g, font, row.name(), nameX, rowY + 18, rowTextMaxW, mouseX, mouseY, tooltipSink);
            }
        }
        g.disableScissor();
        renderScrollbar(g, contentX + leftW - SCROLL_W, playerTop, playerH, rolePlayerScroll, rolePlayerMaxScroll);
        if (!rows.isEmpty() && visiblePlayerRows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.roles.player_search.empty"),
                    contentX + leftW / 2, playerTop + playerH / 2, MUTED);
        }

        renderKindBar(g, mouseX, mouseY, rightX, rightW);
        if (pickingModifiers()) {
            renderModifierList(g, mouseX, mouseY, rightX, rightW);
        } else {
            renderFactionBar(g, font, selectedFaction, mouseX, mouseY, rightX, factionBarY(), rightW, tooltipSink);
            renderRoleList(g, mouseX, mouseY, rightX, rightW);
        }

        ActionBarLayout bar = actionBarLayout();
        drawActionButton(g, font, mouseX, mouseY, bar.undoX, bar.btnY, bar.undoW,
                AdminPanelHistoryClient.canUndo(),
                "screen.qihai.admin_panel.history.undo", 0xAA6A5A2A, 0x885A4A22, 0xFFC9A227, tooltipSink);
        drawActionButton(g, font, mouseX, mouseY, bar.applyX, bar.btnY, bar.applyW,
                bar.canApply,
                bar.applyKey, 0xAA3A6A3A, 0x882A5A42, GREEN, tooltipSink);
        drawActionButton(g, font, mouseX, mouseY, bar.reapplyX, bar.btnY, bar.reapplyW,
                AdminPanelHistoryClient.canReapply(),
                "screen.qihai.admin_panel.history.reapply", 0xAA3A5A6A, 0x882A4A5A, 0xFF5EB7D8, tooltipSink);
        if (bar.prebook) {
            drawActionButton(g, font, mouseX, mouseY, bar.clearX, bar.btnY, bar.clearW,
                    bar.canClear,
                    bar.clearKey, 0xAA6A2A2A, 0x885A2A2A, RED, tooltipSink);
        }

        if (rows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.empty"),
                    contentX + leftW / 2, playerListTop() + playerListHeight() / 2, MUTED);
        }
    }

    private void renderKindBar(GuiGraphics g, int mouseX, int mouseY, int x, int totalW) {
        int y = kindBarY();
        int gap = 2;
        int btnW = (totalW - gap) / 2;
        drawKindButton(g, mouseX, mouseY, x, y, btnW, false,
                "screen.qihai.admin_panel.prebook.kind.role");
        drawKindButton(g, mouseX, mouseY, x + btnW + gap, y, x + totalW - (x + btnW + gap), true,
                "screen.qihai.admin_panel.prebook.kind.modifier");
    }

    private void drawKindButton(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w,
                                boolean modifier, String key) {
        boolean selected = prebookModifiers == modifier;
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + FACTION_H;
        int color = modifier ? 0xFFAA77DD : 0xFF88CC66;
        int bg = selected
                ? blendColors(0xFF1A1008, color, 0.55F)
                : hover ? blendColors(0xFF1A1008, color, 0.28F) : 0xCC1A1008;
        g.fill(x, y, x + w, y + FACTION_H, bg);
        g.renderOutline(x, y, w, FACTION_H, selected || hover ? color : BORDER);
        drawFittedCentered(g, font, Component.translatable(key), x, y, w, FACTION_H,
                selected ? TEXT : MUTED, mouseX, mouseY, tooltipSink);
    }

    private void renderRoleList(GuiGraphics g, int mouseX, int mouseY, int rightX, int rightW) {
        int roleTop = roleListTop();
        int roleH = roleListHeight();
        g.enableScissor(rightX, roleTop, rightX + rightW, roleTop + roleH);
        int ry = roleTop - roleListScroll;
        for (int i = 0; i < visibleRoleRows.size(); i++) {
            RoleRow rr = visibleRoleRows.get(i);
            int rowY = ry + i * ROLE_ROW_H;
            if (rowY + ROLE_ROW_H < roleTop || rowY > roleTop + roleH) {
                continue;
            }
            boolean selected = selectedRoleId != null && selectedRoleId.equals(rr.role().identifier());
            boolean hover = mouseX >= rightX && mouseX < rightX + rightW
                    && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                    && mouseY >= roleTop && mouseY < roleTop + roleH;
            String bookedBy = isPrebookTab()
                    ? AdminPanelPrebookClient.findHolderOfRole(rr.role().identifier())
                    : null;
            boolean takenByOther = bookedBy != null
                    && (selectedPlayerName == null || !bookedBy.equals(selectedPlayerName));
            int roleColor = rr.role().color() | 0xFF000000;
            int rowBg = selected
                    ? blendColors(0xFF1A1008, roleColor, 0.40F)
                    : hover ? blendColors(0xFF1A1008, roleColor, 0.22F) : 0x221A1008;
            if (takenByOther) {
                rowBg = 0x33100808;
            }
            g.fill(rightX, rowY, rightX + rightW, rowY + ROLE_ROW_H - 2, rowBg);
            g.fill(rightX, rowY, rightX + 3, rowY + ROLE_ROW_H - 2, roleColor);
            Component name = RoleUtils.getRoleName(rr.role());
            if (takenByOther) {
                name = Component.translatable("screen.qihai.admin_panel.prebook.role_taken_label",
                        name, bookedBy);
            }
            int textColor = takenByOther ? MUTED : (selected ? TEXT : 0xFFC8B898);
            drawFittedLeft(g, font, name, rightX + 8, rowY + 6, Math.max(12, rightW - 12), textColor, false,
                    mouseX, mouseY, 10, tooltipSink);
        }
        g.disableScissor();
        renderScrollbar(g, rightX + rightW + 2, roleTop, roleH, roleListScroll, roleListMaxScroll);
        if (!roleRows.isEmpty() && visibleRoleRows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.roles.search.empty"),
                    rightX + rightW / 2, roleTop + roleH / 2, MUTED);
        }
    }

    private void renderModifierList(GuiGraphics g, int mouseX, int mouseY, int rightX, int rightW) {
        int roleTop = roleListTop();
        int roleH = roleListHeight();
        g.enableScissor(rightX, roleTop, rightX + rightW, roleTop + roleH);
        int ry = roleTop - roleListScroll;
        for (int i = 0; i < visibleModifiers.size(); i++) {
            SREModifier modifier = visibleModifiers.get(i);
            int rowY = ry + i * ROLE_ROW_H;
            if (rowY + ROLE_ROW_H < roleTop || rowY > roleTop + roleH) {
                continue;
            }
            boolean selected = selectedModifierId != null && selectedModifierId.equals(modifier.identifier());
            boolean hover = mouseX >= rightX && mouseX < rightX + rightW
                    && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                    && mouseY >= roleTop && mouseY < roleTop + roleH;
            int modColor = modifier.color() | 0xFF000000;
            int rowBg = selected
                    ? blendColors(0xFF1A1008, modColor, 0.40F)
                    : hover ? blendColors(0xFF1A1008, modColor, 0.22F) : 0x221A1008;
            g.fill(rightX, rowY, rightX + rightW, rowY + ROLE_ROW_H - 2, rowBg);
            g.fill(rightX, rowY, rightX + 3, rowY + ROLE_ROW_H - 2, modColor);
            drawFittedLeft(g, font, modifier.getName(), rightX + 8, rowY + 6, Math.max(12, rightW - 12),
                    selected ? TEXT : 0xFFC8B898, false, mouseX, mouseY, 10, tooltipSink);
        }
        g.disableScissor();
        renderScrollbar(g, rightX + rightW + 2, roleTop, roleH, roleListScroll, roleListMaxScroll);
        if (!modifierRows.isEmpty() && visibleModifiers.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.prebook.modifier_empty"),
                    rightX + rightW / 2, roleTop + roleH / 2, MUTED);
        }
    }

    private void drawPrebookModifierLabel(GuiGraphics g, String playerName, int x, int y,
                                          int maxW, int mouseX, int mouseY) {
        ResourceLocation modId = AdminPanelPrebookClient.getBookedModifierId(playerName);
        if (modId == null) {
            drawFittedLeft(g, font, Component.translatable("screen.qihai.admin_panel.prebook.modifier_none"),
                    x, y, maxW, MUTED, false, mouseX, mouseY, 10, tooltipSink);
            return;
        }
        SREModifier modifier = HMLModifiers.getModifier(modId);
        Component label = modifier != null ? modifier.getName() : Component.literal(modId.toString());
        int color = modifier != null ? (modifier.color() | 0xFF000000) : MUTED;
        drawFittedLeft(g, font, label, x, y, maxW, color, false, mouseX, mouseY, 10, tooltipSink);
    }

    private float updateHover(int i, boolean hover) {
        float target = hover ? 1f : 0f;
        if (i < hoverAnims.length) {
            hoverAnims[i] += (target - hoverAnims[i]) * 0.22F;
            return hoverAnims[i];
        }
        return target;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (auditSidebar.clickToggle(mouseX, mouseY, panelX, panelY, panelW)) {
                computeLayout();
                playClick();
                return true;
            }
            computeTabBounds();
            Category[] cats = Category.values();
            for (int i = 0; i < cats.length; i++) {
                if (mouseX >= tabX[i] && mouseX < tabX[i] + tabW[i]
                        && mouseY >= tabBarY && mouseY < tabBarY + TAB_BAR_H) {
                    if (selectedCatIdx != i) {
                        selectedCatIdx = i;
                        scrollOffset = 0;
                        rolePlayerScroll = 0;
                        roleListScroll = 0;
                        infoTab.resetScroll();
                        darkRoomTab.resetScroll();
                        dummyTab.resetScroll();
                        computeLayout();
                        if (i == Category.ROLES.ordinal()) {
                            ClientPlayNetworking.send(new AdminPanelRoleRefreshC2SPayload());
                            lastRoleRefreshGameTime = minecraft != null && minecraft.level != null
                                    ? minecraft.level.getGameTime() : -1L;
                        } else if (i == Category.PREBOOK.ordinal()) {
                            ClientPlayNetworking.send(new AdminPanelPrebookRefreshC2SPayload());
                            lastPrebookRefreshGameTime = minecraft != null && minecraft.level != null
                                    ? minecraft.level.getGameTime() : -1L;
                        } else if (i == Category.INFO.ordinal()) {
                            applyPlayerFilter();
                            ClientPlayNetworking.send(new AdminPanelRoleRefreshC2SPayload());
                            lastRoleRefreshGameTime = minecraft != null && minecraft.level != null
                                    ? minecraft.level.getGameTime() : -1L;
                            infoTab.onTabSelected(minecraft, selectedPlayerName);
                        } else if (i == Category.DARK_ROOM.ordinal()) {
                            darkRoomTab.refreshLists(rows, this::matchesPlayerSearch, contentY, contentH);
                        } else if (i == Category.TRAINING_DUMMY.ordinal()) {
                            dummyTab.onTabSelected(minecraft);
                        }
                        playClick();
                    }
                    return true;
                }
            }
            if (isPlayersTab()) {
                return clickAuthToggle(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isInfoTab()) {
                return infoTab.mouseClicked(minecraft, visiblePlayerRows, selectedPlayerName,
                        name -> selectedPlayerName = name,
                        mouseX, mouseY, contentX, contentY, contentW, contentH, this::playClick)
                        || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isRolePickerTab()) {
                return clickRolePage(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isInGameTab()) {
                return AdminPanelInGameTab.mouseClicked(minecraft, mouseX, mouseY,
                        contentX, contentY, contentW, this::playClick)
                        || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isDarkRoomTab()) {
                return darkRoomTab.mouseClicked(mouseX, mouseY,
                        contentX, contentY, contentW, contentH, this::playClick)
                        || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isTrainingDummyTab()) {
                return dummyTab.mouseClicked(font, minecraft, visibleRoleRows,
                        selectedFaction,
                        idx -> {
                            selectedFaction = idx;
                            applyRoleFilter();
                        },
                        selectedRoleId,
                        id -> selectedRoleId = id,
                        mouseX, mouseY, contentX, contentY, contentW, contentH, this::playClick)
                        || super.mouseClicked(mouseX, mouseY, button);
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean clickAuthToggle(double mouseX, double mouseY) {
        int listTop = authListTop();
        int listH = authListHeight();
        int y = listTop - scrollOffset;
        for (int i = 0; i < visiblePlayerRows.size(); i++) {
            PlayerRow row = visiblePlayerRows.get(i);
            int rowY = y + i * ROW_H;
            int tx = contentX + contentW - TOGGLE_W - 6;
            int ty = rowY + (ROW_H - 4 - TOGGLE_H) / 2;
            if (AdminPanelAuthClient.isSelfSuperAdmin()
                    && !AdminPanelAccess.isForcedOwnerName(row.name())
                    && mouseX >= tx && mouseX < tx + TOGGLE_W
                    && mouseY >= ty && mouseY < ty + TOGGLE_H
                    && mouseY >= listTop && mouseY < listTop + listH) {
                boolean next = !AdminPanelAuthClient.isAuthorized(row.name());
                ClientPlayNetworking.send(new AdminPanelAuthToggleC2SPayload(row.name(), next));
                playClick();
                return true;
            }
        }
        return false;
    }

    private boolean clickKindBar(double mouseX, double mouseY) {
        if (!isRolePickerTab()) {
            return false;
        }
        int x = roleColumnX();
        int y = kindBarY();
        int totalW = roleColumnW();
        int gap = 2;
        int btnW = (totalW - gap) / 2;
        if (mouseY < y || mouseY >= y + FACTION_H) {
            return false;
        }
        if (mouseX >= x && mouseX < x + btnW) {
            if (prebookModifiers) {
                prebookModifiers = false;
                roleListScroll = 0;
                applyRoleFilter();
                playClick();
            }
            return true;
        }
        int modX = x + btnW + gap;
        if (mouseX >= modX && mouseX < x + totalW) {
            if (!prebookModifiers) {
                prebookModifiers = true;
                roleListScroll = 0;
                applyModifierFilter();
                playClick();
            }
            return true;
        }
        return false;
    }

    private boolean clickRolePage(double mouseX, double mouseY) {
        int leftW = (int) (contentW * 0.42F);
        int rightX = contentX + leftW + GAP;
        int rightW = contentW - leftW - GAP;

        ActionBarLayout bar = actionBarLayout();
        if (hitActionButton(mouseX, mouseY, bar.undoX, bar.btnY, bar.undoW)
                && AdminPanelHistoryClient.canUndo()) {
            ClientPlayNetworking.send(new AdminPanelUndoC2SPayload());
            playClick();
            return true;
        }
        if (bar.canApply && hitActionButton(mouseX, mouseY, bar.applyX, bar.btnY, bar.applyW)) {
            if (bar.prebook) {
                ClientPlayNetworking.send(new AdminPanelPrebookSetC2SPayload(
                        selectedPlayerName, bar.pickedId.toString(), bar.pickingModifier));
            } else if (bar.pickingModifier) {
                ClientPlayNetworking.send(new AdminPanelGiveModifierC2SPayload(
                        selectedPlayerName, bar.pickedId.toString()));
            } else {
                ClientPlayNetworking.send(new AdminPanelChangeRoleC2SPayload(
                        selectedPlayerName, selectedRoleId.toString()));
            }
            playClick();
            return true;
        }
        if (hitActionButton(mouseX, mouseY, bar.reapplyX, bar.btnY, bar.reapplyW)
                && AdminPanelHistoryClient.canReapply()) {
            ClientPlayNetworking.send(new AdminPanelReapplyC2SPayload());
            playClick();
            return true;
        }
        if (bar.prebook && bar.canClear
                && hitActionButton(mouseX, mouseY, bar.clearX, bar.btnY, bar.clearW)) {
            ClientPlayNetworking.send(new AdminPanelPrebookSetC2SPayload(
                    selectedPlayerName, "", bar.pickingModifier));
            playClick();
            return true;
        }

        boolean prebook = bar.prebook;
        boolean pickingModifier = bar.pickingModifier;
        if (clickKindBar(mouseX, mouseY)) {
            return true;
        }
        if (!pickingModifier) {
            int hitFaction = hitFactionBar(font, mouseX, mouseY, roleColumnX(), factionBarY(), roleColumnW());
            if (hitFaction >= 0) {
                if (selectedFaction != hitFaction) {
                    selectedFaction = hitFaction;
                    roleListScroll = 0;
                    applyRoleFilter();
                    playClick();
                }
                return true;
            }
        }

        int playerTop = playerListTop();
        int playerH = playerListHeight();
        int y = playerTop - rolePlayerScroll;
        for (int i = 0; i < visiblePlayerRows.size(); i++) {
            PlayerRow row = visiblePlayerRows.get(i);
            int rowY = y + i * ROW_H;
            if (mouseX >= contentX && mouseX < contentX + leftW
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= playerTop && mouseY < playerTop + playerH) {
                selectedPlayerName = row.name();
                if (pickingModifier) {
                    if (prebook) {
                        ResourceLocation current = AdminPanelPrebookClient.getBookedModifierId(row.name());
                        if (current != null) {
                            selectedModifierId = current;
                        }
                    }
                } else {
                    ResourceLocation current = prebook
                            ? AdminPanelPrebookClient.getBookedRoleId(row.name())
                            : AdminPanelRoleClient.getRoleId(row.name());
                    if (current != null && !hiddenRole(current)) {
                        selectedRoleId = current;
                    } else {
                        selectedRoleId = null;
                    }
                }
                playClick();
                return true;
            }
        }

        int roleTop = roleListTop();
        int roleH = roleListHeight();
        int ry = roleTop - roleListScroll;
        if (pickingModifier) {
            for (int i = 0; i < visibleModifiers.size(); i++) {
                SREModifier modifier = visibleModifiers.get(i);
                int rowY = ry + i * ROLE_ROW_H;
                if (mouseX >= rightX && mouseX < rightX + rightW
                        && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                        && mouseY >= roleTop && mouseY < roleTop + roleH) {
                    selectedModifierId = modifier.identifier();
                    playClick();
                    return true;
                }
            }
            return false;
        }
        for (int i = 0; i < visibleRoleRows.size(); i++) {
            RoleRow rr = visibleRoleRows.get(i);
            int rowY = ry + i * ROLE_ROW_H;
            if (mouseX >= rightX && mouseX < rightX + rightW
                    && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                    && mouseY >= roleTop && mouseY < roleTop + roleH) {
                selectedRoleId = rr.role().identifier();
                playClick();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (auditSidebar.mouseScrolled(mouseX, mouseY, scrollY, auditX, auditW, contentY, contentH)) {
            return true;
        }
        if (isPlayersTab()) {
            int listTop = authListTop();
            int listH = authListHeight();
            if (maxScroll > 0
                    && mouseX >= contentX && mouseX < contentX + contentW
                    && mouseY >= listTop && mouseY < listTop + listH) {
                scrollOffset = Mth.clamp(scrollOffset - (int) (scrollY * ROW_H), 0, maxScroll);
                return true;
            }
        } else if (isInfoTab()) {
            if (infoTab.mouseScrolled(mouseX, mouseY, scrollY, contentX, contentY, contentW, contentH)) {
                return true;
            }
        } else if (isRolePickerTab()) {
            int leftW = (int) (contentW * 0.42F);
            int rightX = contentX + leftW + GAP;
            int rightW = contentW - leftW - GAP;
            int roleTop = roleListTop();
            int roleH = roleListHeight();
            int playerTop = playerListTop();
            int playerH = playerListHeight();
            if (mouseX >= contentX && mouseX < contentX + leftW
                    && mouseY >= playerTop && mouseY < playerTop + playerH && rolePlayerMaxScroll > 0) {
                rolePlayerScroll = Mth.clamp(
                        rolePlayerScroll - (int) (scrollY * ROW_H), 0, rolePlayerMaxScroll);
                return true;
            }
            if (mouseX >= rightX && mouseX < rightX + rightW
                    && mouseY >= roleTop && mouseY < roleTop + roleH && roleListMaxScroll > 0) {
                roleListScroll = Mth.clamp(
                        roleListScroll - (int) (scrollY * ROLE_ROW_H), 0, roleListMaxScroll);
                return true;
            }
        } else if (isDarkRoomTab()) {
            if (darkRoomTab.mouseScrolled(mouseX, mouseY, scrollY, contentX, contentY, contentW, contentH)) {
                return true;
            }
        } else if (isTrainingDummyTab()) {
            if (dummyTab.mouseScrolled(minecraft, mouseX, mouseY, scrollY, contentX, contentY, contentW, contentH)) {
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void playClick() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        }
    }

    public void onAuthSynced() {
        refreshPlayers();
        refreshRoleCatalog();
    }

    public void onRoleSynced() {
        refreshPlayers();
    }

    public void onPrebookSynced() {
        refreshPlayers();
    }

    public void onInfoSynced() {
        refreshPlayers();
    }

    public void onAuditSynced() {
        if (auditSidebar.canView()) {
            computeLayout();
        }
    }

    public void onDarkRoomSynced() {
        darkRoomTab.refreshLists(rows, this::matchesPlayerSearch, contentY, contentH);
    }

    public void onDummySynced() {
        dummyTab.onDummySynced(isTrainingDummyTab(), contentX, contentY, contentW, contentH);
    }

    private ActionBarLayout actionBarLayout() {
        int listH = contentH - APPLY_H - 6;
        int btnY = contentY + listH + 4;
        boolean prebook = isPrebookTab();
        boolean pickingModifier = pickingModifiers();
        ResourceLocation pickedId = pickingModifier ? selectedModifierId : selectedRoleId;
        boolean canApply = prebook
                ? !AdminPanelPrebookClient.isGameRunning() && selectedPlayerName != null && pickedId != null
                : AdminPanelRoleClient.isGameRunning() && selectedPlayerName != null && pickedId != null;
        if (canApply && prebook && !pickingModifier && pickedId != null
                && AdminPanelPrebookClient.isRoleBookedByOther(selectedPlayerName, pickedId)) {
            canApply = false;
        }
        boolean canClear = prebook
                && !AdminPanelPrebookClient.isGameRunning()
                && selectedPlayerName != null
                && (pickingModifier
                ? AdminPanelPrebookClient.getBookedModifierId(selectedPlayerName) != null
                : AdminPanelPrebookClient.getBookedRoleId(selectedPlayerName) != null);
        String applyKey = prebook
                ? (pickingModifier
                ? "screen.qihai.admin_panel.prebook.modifier_apply"
                : "screen.qihai.admin_panel.prebook.apply")
                : (pickingModifier
                ? "screen.qihai.admin_panel.roles.modifier_apply"
                : "screen.qihai.admin_panel.roles.apply");
        String clearKey = pickingModifier
                ? "screen.qihai.admin_panel.prebook.modifier_clear"
                : "screen.qihai.admin_panel.prebook.clear";
        int undoIdeal = Math.max(48, font.width(Component.translatable("screen.qihai.admin_panel.history.undo")) + 14);
        int applyIdeal = Math.max(72, font.width(Component.translatable(applyKey)) + 16);
        int reapplyIdeal = Math.max(58, font.width(Component.translatable("screen.qihai.admin_panel.history.reapply")) + 14);
        int clearIdeal = prebook ? Math.max(56, font.width(Component.translatable(clearKey)) + 14) : 0;
        int gap = contentW < 240 ? 4 : GAP;
        int[] ideals = prebook
                ? new int[]{undoIdeal, applyIdeal, reapplyIdeal, clearIdeal}
                : new int[]{undoIdeal, applyIdeal, reapplyIdeal};
        int[] widths = AdminPanelLayout.distributeWidths(contentW, gap, ideals, false);
        int undoW = widths[0];
        int applyW = widths[1];
        int reapplyW = widths[2];
        int clearW = prebook ? widths[3] : 0;
        int totalBtnW = undoW + gap + applyW + gap + reapplyW + (prebook ? gap + clearW : 0);
        int startX = contentX + Math.max(0, (contentW - totalBtnW) / 2);
        int undoX = startX;
        int applyX = undoX + undoW + gap;
        int reapplyX = applyX + applyW + gap;
        int clearX = reapplyX + reapplyW + gap;
        return new ActionBarLayout(btnY, undoX, applyX, reapplyX, clearX, undoW, applyW, reapplyW, clearW,
                canApply, canClear, prebook, pickingModifier, pickedId, applyKey, clearKey);
    }

    private record ActionBarLayout(
            int btnY,
            int undoX,
            int applyX,
            int reapplyX,
            int clearX,
            int undoW,
            int applyW,
            int reapplyW,
            int clearW,
            boolean canApply,
            boolean canClear,
            boolean prebook,
            boolean pickingModifier,
            ResourceLocation pickedId,
            String applyKey,
            String clearKey
    ) {
    }
}
