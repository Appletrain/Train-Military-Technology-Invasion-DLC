package io.qihai.client.screen;

import io.qihai.client.admin.AdminPanelAuditClient;
import io.qihai.client.admin.AdminPanelAuthClient;
import io.qihai.client.admin.AdminPanelDarkRoomClient;
import io.qihai.client.admin.AdminPanelDummyClient;
import io.qihai.client.admin.AdminPanelHistoryClient;
import io.qihai.client.admin.AdminPanelInfoClient;
import io.qihai.client.admin.AdminPanelPrebookClient;
import io.qihai.client.admin.AdminPanelRoleClient;
import io.qihai.content.admin.AdminPanelAuditLog;
import io.qihai.content.admin.AdminPanelAuthSavedData;
import io.qihai.content.admin.DummyShopAvatarRoles;
import io.qihai.content.entity.TrainingDummyEntity;
import io.qihai.content.entity.TrainingDummySkin;
import io.qihai.network.AdminPanelAdjustTimeC2SPayload;
import io.qihai.network.AdminPanelFreezeTimeC2SPayload;
import io.qihai.network.AdminPanelAuthToggleC2SPayload;
import io.qihai.network.AdminPanelChangeRoleC2SPayload;
import io.qihai.network.AdminPanelDarkRoomToggleC2SPayload;
import io.qihai.network.AdminPanelDummyInfoRefreshC2SPayload;
import io.qihai.network.AdminPanelDummySelectSlotC2SPayload;
import io.qihai.network.AdminPanelDummyChangeRoleC2SPayload;
import io.qihai.network.AdminPanelDummyParticipateC2SPayload;
import io.qihai.network.AdminPanelDummyLockC2SPayload;
import io.qihai.network.AdminPanelDummyClickC2SPayload;
import io.qihai.network.AdminPanelDummyRemoveC2SPayload;
import io.qihai.network.AdminPanelDummyRemoveC2SPayload;
import io.qihai.network.AdminPanelDummyUseSkillC2SPayload;
import io.qihai.network.AdminPanelDummyBuyShopC2SPayload;
import io.qihai.network.AdminPanelDummySelectAvatarC2SPayload;
import io.qihai.network.AdminPanelDummyInfoSyncS2CPayload;
import io.qihai.network.AdminPanelDummyRefreshC2SPayload;
import io.qihai.network.AdminPanelDummySyncS2CPayload;
import io.qihai.network.AdminPanelInfoSyncS2CPayload;
import io.qihai.network.AdminPanelGiveModifierC2SPayload;
import io.qihai.network.AdminPanelInfoAdjustC2SPayload;
import io.qihai.network.AdminPanelInfoRefreshC2SPayload;
import io.qihai.network.AdminPanelPrebookRefreshC2SPayload;
import io.qihai.network.AdminPanelPrebookSetC2SPayload;
import io.qihai.network.AdminPanelReapplyC2SPayload;
import io.qihai.network.AdminPanelRoleRefreshC2SPayload;
import io.qihai.network.AdminPanelSpawnDummyC2SPayload;
import io.qihai.network.AdminPanelUndoC2SPayload;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.client.util.PinYinUtils;
import io.wifi.starrailexpress.game.GameUtils;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import org.agmas.harpymodloader.modded_murder.PlayerRoleWeightManager;
import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.noellesroles.utils.RoleUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 管理面板：玩家授权 + 对局中更改身份。
 */
public class AdminPanelScreen extends Screen {

    private static final int BG_TOP = 0xD81A1008;
    private static final int BG_BOTTOM = 0xD820140A;
    private static final int BORDER = 0xFF8B6914;
    private static final int GOLD = 0xFFD4AF37;
    private static final int TEXT = 0xFFFFF4DC;
    private static final int MUTED = 0xFF9E8B6E;
    private static final int GREEN = 0xFF72C17B;
    private static final int RED = 0xFFE06B65;

    private static final int TAB_BAR_H = 22;
    private static final int TAB_GAP = 3;
    private static final int PANEL_PAD = 10;
    private static final int BANNER_H = 28;
    private static final int ROW_H = 42;
    private static final int ROLE_ROW_H = 22;
    private static final int FACE = 26;
    private static final int DUMMY_AVATAR = 16;
    private static final int DUMMY_AVATAR_GAP = 4;
    private static final int SCROLL_W = 5;
    private static final int TOGGLE_W = 52;
    private static final int TOGGLE_H = 18;
    private static final int APPLY_H = 22;
    private static final int GAP = 8;
    private static final int SEARCH_H = 16;
    private static final int SEARCH_GAP = 4;
    private static final int FACTION_H = 16;
    private static final int AUDIT_W = 168;
    private static final int AUDIT_LINE_H = 22;
    private static final DateTimeFormatter AUDIT_TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss");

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

    private record PlayerRow(String name, ResourceLocation skin, boolean owner) {
    }

    private record RoleRow(SRERole role) {
    }

    /** 与角色介绍页同一套阵营划分。未知阵营归入中立，避免选不中。 */
    private enum Faction {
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

    private int selectedCatIdx = 0;
    private final int[] tabX = new int[Category.values().length];
    private final int[] tabW = new int[Category.values().length];

    private int panelX, panelY, panelW, panelH;
    private int contentX, contentY, contentW, contentH;
    private int tabBarY;
    private int auditX;
    private int auditW;
    private boolean auditCollapsed;
    private int auditScroll;
    private int auditMaxScroll;
    private Component hoveredTooltip;
    private static final int AUDIT_TOGGLE_W = 16;
    private static final int AUDIT_TOGGLE_H = 14;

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
    private int infoPlayerScroll;
    private int infoPlayerMaxScroll;
    private int infoActionScroll;
    private int infoActionMaxScroll;
    private int darkLeftScroll;
    private int darkLeftMaxScroll;
    private int darkRightScroll;
    private int darkRightMaxScroll;
    private final List<PlayerRow> darkLeftRows = new ArrayList<>();
    private final List<PlayerRow> darkRightRows = new ArrayList<>();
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
    /** 是否显示假人名字输入与生成按钮；点开假人信息时自动关闭。 */
    private boolean dummySpawnFormOpen = true;
    private UUID selectedDummyId;
    private int dummyInvPage;
    /** 假人左/右键间隔（秒）。 */
    private int dummyClickIntervalSec = 1;
    /** false=只按一次，true=连点。 */
    private boolean dummyClickRepeatMode;
    private boolean dummyLeftRepeating;
    private boolean dummyRightRepeating;
    private long lastDummyRefreshGameTime = -1L;
    private long lastDummyInfoRefreshGameTime = -1L;

    private String selectedPlayerName;
    private ResourceLocation selectedRoleId;
    private long lastRoleRefreshGameTime = -1L;
    private long lastPrebookRefreshGameTime = -1L;
    private long lastInfoRefreshGameTime = -1L;
    private int selectedFaction;
    /** 身份/预定页右侧小栏：false 为身份，true 为修饰符。 */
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
        initDummyNameBox();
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
            infoPlayerScroll = 0;
            scrollOffset = 0;
            darkLeftScroll = 0;
            darkRightScroll = 0;
            applyPlayerFilter();
        });
        layoutPlayerSearchBox();
        addRenderableWidget(playerSearchBox);
    }

    private boolean isPlayersTab() {
        return selectedCatIdx == Category.PLAYERS.ordinal();
    }

    private boolean showsPlayerSearch() {
        return isRolePickerTab() || isInfoTab() || isPlayersTab() || isDarkRoomTab();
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
            w = infoLeftW();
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

    private void syncWidgets() {
        layoutPlayerSearchBox();
        layoutRoleSearchBox();
        layoutDummyNameBox();
    }

    private void initDummyNameBox() {
        dummyNameBox = new EditBox(font, dummyNameBoxX(), dummyNameBoxY(), dummyRightW(), SEARCH_H,
                Component.translatable("screen.qihai.admin_panel.training_dummy.name"));
        dummyNameBox.setMaxLength(TrainingDummyEntity.MAX_NAME_LENGTH);
        dummyNameBox.setValue(dummyName);
        dummyNameBox.setHint(Component.translatable("screen.qihai.admin_panel.training_dummy.name")
                .withStyle(ChatFormatting.DARK_GRAY));
        dummyNameBox.setResponder(text -> dummyName = text);
        layoutDummyNameBox();
        addRenderableWidget(dummyNameBox);
    }

    private void layoutDummyNameBox() {
        if (dummyNameBox == null) {
            return;
        }
        boolean show = isTrainingDummyTab() && dummySpawnFormOpen;
        dummyNameBox.setVisible(show);
        if (!show) {
            dummyNameBox.setFocused(false);
            return;
        }
        dummyNameBox.setX(dummyNameBoxX());
        dummyNameBox.setY(dummyNameBoxY());
        dummyNameBox.setWidth(Math.max(40, dummyRightW() - dummySpawnToggleW() - 4));
    }

    private boolean isDummySpawnFormVisible() {
        return isTrainingDummyTab() && dummySpawnFormOpen;
    }

    private int dummySpawnToggleW() {
        return 36;
    }

    private int dummySpawnToggleH() {
        return SEARCH_H;
    }

    private int dummySpawnToggleX() {
        return dummyRightX() + dummyRightW() - dummySpawnToggleW();
    }

    private int dummySpawnToggleY() {
        return contentY + 4;
    }

    private void initRoleSearch() {
        int rightX = roleColumnX();
        int rightW = roleColumnW();
        roleSearchBox = new EditBox(font, rightX, contentY, rightW, SEARCH_H,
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

    private boolean showAuditColumn() {
        return AdminPanelAuditClient.canView();
    }

    private boolean isAuditPanelExpanded() {
        return showAuditColumn() && !auditCollapsed;
    }

    private int auditToggleX() {
        return panelX + panelW - PANEL_PAD - AUDIT_TOGGLE_W;
    }

    private int auditToggleY() {
        return panelY + 5;
    }

    private void computeLayout() {
        AdminPanelLayout.PanelGeometry geom = AdminPanelLayout.computePanelGeometry(
                width, height, isInfoTab(), showAuditColumn(), auditCollapsed);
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
            rows.add(new PlayerRow(name, skin, AdminPanelAuthSavedData.OWNER.equals(name)));
        }
        rows.sort(Comparator
                .comparing((PlayerRow r) -> !r.owner)
                .thenComparing(r -> r.name, String.CASE_INSENSITIVE_ORDER));
        applyPlayerFilter();
        if (selectedPlayerName != null
                && rows.stream().noneMatch(r -> r.name.equals(selectedPlayerName))) {
            selectedPlayerName = null;
        }
    }

    private void refreshDarkRoomLists() {
        darkLeftRows.clear();
        darkRightRows.clear();
        for (PlayerRow row : rows) {
            if (!matchesPlayerSearch(row.name)) {
                continue;
            }
            if (AdminPanelDarkRoomClient.contains(row.name)) {
                darkRightRows.add(row);
            } else {
                darkLeftRows.add(row);
            }
        }
        int listH = darkRoomListHeight();
        darkLeftMaxScroll = Math.max(0, darkLeftRows.size() * ROW_H - listH);
        darkRightMaxScroll = Math.max(0, darkRightRows.size() * ROW_H - listH);
        darkLeftScroll = Mth.clamp(darkLeftScroll, 0, darkLeftMaxScroll);
        darkRightScroll = Mth.clamp(darkRightScroll, 0, darkRightMaxScroll);
    }

    private void refreshRoleCatalog() {
        roleRows.clear();
        for (SRERole role : TMMRoles.ROLES.values()) {
            if (role != null) {
                roleRows.add(new RoleRow(role));
            }
        }
        roleRows.sort(Comparator.comparing(
                r -> RoleUtils.getRoleName(r.role()).getString(),
                String.CASE_INSENSITIVE_ORDER));
        applyRoleFilter();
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
        if (name.toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (modifier.identifier().toString().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (PinYinUtils.contains(query, name)) {
            return true;
        }
        return roleInitials(name).contains(query);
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
            if (matchesPlayerSearch(row.name)) {
                visiblePlayerRows.add(row);
            }
        }
        int pickerH = playerListHeight();
        rolePlayerMaxScroll = Math.max(0, visiblePlayerRows.size() * ROW_H - pickerH);
        rolePlayerScroll = Mth.clamp(rolePlayerScroll, 0, rolePlayerMaxScroll);
        int infoH = infoPlayerListHeight();
        infoPlayerMaxScroll = Math.max(0, visiblePlayerRows.size() * ROW_H - infoH);
        infoPlayerScroll = Mth.clamp(infoPlayerScroll, 0, infoPlayerMaxScroll);
        int authH = authListHeight();
        maxScroll = Math.max(0, visiblePlayerRows.size() * ROW_H - authH);
        scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll);
        refreshDarkRoomLists();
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

    /** 阵营栏，以及中文名、角色 id、全拼或声母缩写。 */
    private boolean matchesRoleSearch(SRERole role) {
        if (!matchesFaction(role)) {
            return false;
        }
        if (roleSearch == null || roleSearch.isBlank()) {
            return true;
        }
        String query = roleSearch.toLowerCase(Locale.ROOT).replace(" ", "");
        String name = RoleUtils.getRoleName(role).getString();
        if (name.toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (role.identifier().toString().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (PinYinUtils.contains(query, name)) {
            return true;
        }
        return roleInitials(name).contains(query);
    }

    private boolean matchesFaction(SRERole role) {
        int type = PlayerRoleWeightManager.getRoleType(role);
        Faction faction = Faction.values()[selectedFaction];
        return switch (faction) {
            case INNOCENT -> type == 0 || type == 1;
            case VIGILANTE -> type == 5;
            case KILLER -> type == 4;
            case NEUTRAL_KILLER -> type == 3;
            case NEUTRAL -> type == 2 || type < 0;
        };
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

    private int infoPlayerListTop() {
        return contentY + SEARCH_H + SEARCH_GAP;
    }

    private int infoPlayerListHeight() {
        return Math.max(1, contentH - SEARCH_H - SEARCH_GAP);
    }

    private int authListTop() {
        return contentY + SEARCH_H + SEARCH_GAP;
    }

    private int authListHeight() {
        return Math.max(1, contentH - SEARCH_H - SEARCH_GAP);
    }

    private int darkRoomTitleY() {
        return contentY + SEARCH_H + SEARCH_GAP;
    }

    private int darkRoomListTop() {
        return darkRoomTitleY() + 12;
    }

    private int darkRoomListHeight() {
        return Math.max(1, contentY + contentH - darkRoomListTop());
    }

    private int pickerBottom() {
        return contentY + contentH - APPLY_H - 6;
    }

    /** 「身份 / 修饰符」小栏（局内更改与局外预定共用）。 */
    private int kindBarY() {
        return playerListTop();
    }

    private boolean pickingModifiers() {
        return isRolePickerTab() && prebookModifiers;
    }

    private int factionBarY() {
        if (isRolePickerTab()) {
            return kindBarY() + FACTION_H + SEARCH_GAP;
        }
        return playerListTop();
    }

    private int roleListTop() {
        if (pickingModifiers()) {
            return kindBarY() + FACTION_H + SEARCH_GAP;
        }
        return factionBarY() + FACTION_H + SEARCH_GAP;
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
        if (isInfoTab() && selectedPlayerName != null
                && (lastInfoRefreshGameTime < 0 || gt - lastInfoRefreshGameTime >= 40L)) {
            requestInfoRefresh();
        }
        if (isTrainingDummyTab()
                && (lastDummyRefreshGameTime < 0 || gt - lastDummyRefreshGameTime >= 40L)) {
            lastDummyRefreshGameTime = gt;
            ClientPlayNetworking.send(new AdminPanelDummyRefreshC2SPayload());
        }
        if (isTrainingDummyTab() && selectedDummyId != null
                && (lastDummyInfoRefreshGameTime < 0 || gt - lastDummyInfoRefreshGameTime >= 40L)) {
            requestDummyInfoRefresh();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hoveredTooltip = null;
        syncWidgets();
        super.render(g, mouseX, mouseY, partialTick);
        renderTabBar(g, mouseX, mouseY);
        renderBanner(g, mouseX, mouseY);
        if (selectedCatIdx == Category.PLAYERS.ordinal()) {
            renderPlayerAuthList(g, mouseX, mouseY);
        } else if (isInfoTab()) {
            renderInfoPage(g, mouseX, mouseY);
        } else if (isRolePickerTab()) {
            renderRoleChangePage(g, mouseX, mouseY);
        } else if (isInGameTab()) {
            renderInGameControlPage(g, mouseX, mouseY);
        } else if (isDarkRoomTab()) {
            renderDarkRoomPage(g, mouseX, mouseY);
        } else if (isTrainingDummyTab()) {
            renderTrainingDummyPage(g, mouseX, mouseY);
        }
        if (isAuditPanelExpanded()) {
            renderAuditColumn(g, mouseX, mouseY);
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
        int titleMaxW = showAuditColumn()
                ? Math.max(40, auditToggleX() - contentX - 6)
                : Math.max(40, panelX + panelW - PANEL_PAD - contentX);
        drawFittedLeft(g, Component.translatable(cat.labelKey).withStyle(ChatFormatting.BOLD),
                contentX, panelY + 8, titleMaxW, cat.color, false, mouseX, mouseY, 10);
        if (showAuditColumn()) {
            drawAuditToggleButton(g, mouseX, mouseY);
        }
        if (selectedCatIdx == Category.ROLES.ordinal() && !AdminPanelRoleClient.isGameRunning()) {
            return;
        }
        if (selectedCatIdx == Category.IN_GAME.ordinal() && !isMatchRunning()) {
            return;
        }
        if (selectedCatIdx == Category.PREBOOK.ordinal() && AdminPanelPrebookClient.isGameRunning()) {
            return;
        }
        String hintKey = switch (Category.values()[selectedCatIdx]) {
            case ROLES -> "screen.qihai.admin_panel.hint.roles";
            case IN_GAME -> "screen.qihai.admin_panel.hint.in_game";
            case PREBOOK -> "screen.qihai.admin_panel.hint.prebook";
            case PLAYERS -> "screen.qihai.admin_panel.hint.players";
            case INFO -> "screen.qihai.admin_panel.hint.info";
            case DARK_ROOM -> "screen.qihai.admin_panel.hint.dark_room";
            case TRAINING_DUMMY -> "screen.qihai.admin_panel.hint.training_dummy";
        };
        int subtitleMaxW = Math.max(40, panelX + panelW - PANEL_PAD - contentX);
        drawFittedLeft(g, Component.translatable(hintKey),
                contentX, panelY + 18, subtitleMaxW, MUTED, false, mouseX, mouseY, 10);
    }

    private void drawAuditToggleButton(GuiGraphics g, int mouseX, int mouseY) {
        int x = auditToggleX();
        int y = auditToggleY();
        boolean hover = mouseX >= x && mouseX < x + AUDIT_TOGGLE_W
                && mouseY >= y && mouseY < y + AUDIT_TOGGLE_H;
        g.fill(x, y, x + AUDIT_TOGGLE_W, y + AUDIT_TOGGLE_H, hover ? 0xAA5A4020 : 0x663A2814);
        g.renderOutline(x, y, AUDIT_TOGGLE_W, AUDIT_TOGGLE_H, hover ? GOLD : BORDER);
        g.drawCenteredString(font, auditCollapsed ? "<" : ">",
                x + AUDIT_TOGGLE_W / 2, y + 3, hover ? GOLD : MUTED);
        if (hover) {
            hoveredTooltip = Component.translatable("screen.qihai.admin_panel.audit.title");
        }
    }

    /** 左栏：假人名单。 */
    private int dummyLeftW() {
        return (int) (contentW * 0.26F);
    }

    /** 中栏：生成 + 快捷栏 / 技能 / 商店。 */
    private int dummyRightX() {
        return contentX + dummyLeftW() + GAP;
    }

    private int dummyRightW() {
        return (int) (contentW * 0.38F);
    }

    /** 右栏：身份阵营与列表。 */
    private int dummyRoleColX() {
        return dummyRightX() + dummyRightW() + GAP;
    }

    private int dummyRoleColW() {
        return Math.max(1, contentW - dummyLeftW() - dummyRightW() - GAP * 2);
    }

    private int dummyNameBoxX() {
        return dummyRightX();
    }

    private int dummyNameBoxY() {
        return contentY + 4;
    }

    private int spawnDummyButtonX() {
        return dummyRightX();
    }

    private int spawnDummyButtonY() {
        return dummyNameBoxY() + SEARCH_H + SEARCH_GAP + 2;
    }

    private int spawnDummyButtonW() {
        return dummyRightW();
    }

    private int dummyListTop() {
        return contentY + 14;
    }

    private int dummyListHeight() {
        return Math.max(1, contentY + contentH - dummyListTop());
    }

    private ResourceLocation steveSkin() {
        return TrainingDummySkin.TEXTURE;
    }

    private void refreshDummyScroll() {
        int listH = dummyListHeight();
        dummyMaxScroll = Math.max(0, AdminPanelDummyClient.count() * ROW_H - listH);
        dummyScroll = Mth.clamp(dummyScroll, 0, dummyMaxScroll);
    }

    private void renderTrainingDummyPage(GuiGraphics g, int mouseX, int mouseY) {
        refreshDummyScroll();
        int leftW = dummyLeftW();
        int listTop = dummyListTop();
        int listH = dummyListHeight();
        List<AdminPanelDummySyncS2CPayload.Entry> entries = AdminPanelDummyClient.entries();

        drawFittedLeft(g, Component.translatable("screen.qihai.admin_panel.training_dummy.count", entries.size())
                        .withStyle(ChatFormatting.BOLD),
                contentX, contentY, Math.max(20, leftW - 4), TEXT, false, mouseX, mouseY, 10);

        g.enableScissor(contentX, listTop, contentX + leftW - SCROLL_W - 2, listTop + listH);
        int y = listTop - dummyScroll;
        ResourceLocation skin = steveSkin();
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
            drawFittedLeft(g, Component.literal(entry.name()), nameX, rowY + 12, nameMaxW, TEXT, false,
                    mouseX, mouseY, 10);
        }
        g.disableScissor();
        renderScrollbar(g, contentX + leftW - SCROLL_W - 1, listTop, listH, dummyScroll, dummyMaxScroll);
        if (entries.isEmpty()) {
            g.drawCenteredString(font,
                    Component.translatable("screen.qihai.admin_panel.training_dummy.empty"),
                    contentX + (leftW - SCROLL_W) / 2, listTop + listH / 2, MUTED);
        }

        g.fill(contentX + leftW + 2, contentY, contentX + leftW + 4, contentY + contentH, 0x338B6914);
        g.fill(dummyRoleColX() - 2, contentY, dummyRoleColX(), contentY + contentH, 0x338B6914);
        drawDummySpawnToggle(g, mouseX, mouseY);
        if (isDummySpawnFormVisible()) {
            drawActionButton(g, mouseX, mouseY,
                    spawnDummyButtonX(), spawnDummyButtonY(), spawnDummyButtonW(),
                    true,
                    "screen.qihai.admin_panel.training_dummy.spawn",
                    0xAA5A4020, 0x88503018, GOLD);
        }
        renderDummyInfo(g, mouseX, mouseY);
        renderDummyRolePicker(g, mouseX, mouseY);
    }

    private void drawDummySpawnToggle(GuiGraphics g, int mouseX, int mouseY) {
        int x = dummySpawnToggleX();
        int y = dummySpawnToggleY();
        int w = dummySpawnToggleW();
        int h = dummySpawnToggleH();
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, hover ? 0xAA5A4020 : 0x88503018);
        g.renderOutline(x, y, w, h, hover ? GOLD : BORDER);
        String key = dummySpawnFormOpen
                ? "screen.qihai.admin_panel.training_dummy.spawn_form.close"
                : "screen.qihai.admin_panel.training_dummy.spawn_form.open";
        drawFittedCentered(g, Component.translatable(key), x, y, w, h, TEXT, mouseX, mouseY);
    }

    private int dummyInfoTop() {
        if (isDummySpawnFormVisible()) {
            return spawnDummyButtonY() + APPLY_H + 8;
        }
        return dummySpawnToggleY() + dummySpawnToggleH() + 8;
    }

    private int dummyNavW() {
        return 14;
    }

    private int dummySlotSize() {
        int avail = dummyRightW() - dummyNavW() * 2 - 4;
        return Math.max(12, Math.min(INFO_SLOT, avail / TrainingDummyEntity.HOTBAR_SIZE));
    }

    private int dummySlotsX() {
        return dummyPrevX() + dummyNavW() + 2;
    }

    private int dummyPrevX() {
        return dummyRightX();
    }

    private int dummyNextX() {
        return dummySlotsX() + dummySlotSize() * TrainingDummyEntity.HOTBAR_SIZE + 2;
    }

    private int dummyInvRowY() {
        return dummyInfoTop() + 14;
    }

    /** 左右切换与快捷栏同排。 */
    private int dummyNavY() {
        return dummyInvRowY();
    }

    private void renderDummyInfo(GuiGraphics g, int mouseX, int mouseY) {
        int x = dummyRightX();
        int w = dummyRightW();
        int top = dummyInfoTop();
        if (selectedDummyId == null) {
            drawFittedCentered(g,
                    Component.translatable("screen.qihai.admin_panel.training_dummy.select"),
                    x, top + 16, w, 12, MUTED, mouseX, mouseY);
            return;
        }
        AdminPanelDummySyncS2CPayload.Entry selected = AdminPanelDummyClient.find(selectedDummyId);
        String titleName = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                ? AdminPanelDummyClient.infoName()
                : selected != null ? selected.name() : "";
        drawFittedLeft(g, Component.translatable("screen.qihai.admin_panel.training_dummy.info", titleName)
                        .withStyle(ChatFormatting.BOLD),
                x, top, w, TEXT, false, mouseX, mouseY, 10);

        if (AdminPanelDummyClient.matchesInfo(selectedDummyId)) {
            dummyInvPage = AdminPanelDummyClient.selectedSlot();
        }
        dummyInvPage = Mth.clamp(dummyInvPage, 0, TrainingDummyEntity.HOTBAR_SIZE - 1);
        int rowY = dummyInvRowY();
        int navW = dummyNavW();
        int slot = dummySlotSize();
        int navY = dummyNavY();
        int navH = Math.max(navW, slot);
        drawDummyNavButton(g, mouseX, mouseY, dummyPrevX(), navY, navW, navH,
                "screen.qihai.admin_panel.training_dummy.prev");
        List<AdminPanelInfoSyncS2CPayload.InvSlot> slots = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                ? AdminPanelDummyClient.inventory() : List.of();
        int slotsX = dummySlotsX();
        for (int i = 0; i < TrainingDummyEntity.HOTBAR_SIZE; i++) {
            drawInvSlot(g, slotsX + i * slot, rowY, slot, slotAt(slots, i), mouseX, mouseY, i == dummyInvPage);
        }
        drawDummyNavButton(g, mouseX, mouseY, dummyNextX(), navY, navW, navH,
                "screen.qihai.admin_panel.training_dummy.next");
        g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.page",
                        dummyInvPage + 1, TrainingDummyEntity.HOTBAR_SIZE),
                x + w / 2, rowY + slot + 2, MUTED);
        renderDummyControls(g, mouseX, mouseY);
    }

    private int dummyParticipateY() {
        return dummyInvRowY() + dummySlotSize() + 14;
    }

    private int dummyLockY() {
        return dummyParticipateY() + APPLY_H + 4;
    }

    private int dummyClickIntervalY() {
        return dummyLockY() + APPLY_H + 4;
    }

    private int dummyClickY() {
        return dummyClickIntervalY() + APPLY_H + 4;
    }

    private int dummySkillY() {
        return dummyClickY() + APPLY_H + 4;
    }

    private int dummySkillHalfW() {
        return (dummyRightW() - 4) / 2;
    }

    private int dummySkillShiftX() {
        return dummyRightX() + dummySkillHalfW() + 4;
    }

    private int dummyExitY() {
        return dummySkillY() + APPLY_H + 4;
    }

    private int dummyClickIntervalBtnW() {
        return 18;
    }

    private int dummyClickModeW() {
        return Math.max(40, dummyRightW() - dummyClickIntervalBtnW() * 2 - 56);
    }

    private int dummyCurrentRoleY() {
        return dummyExitY() + APPLY_H + 6;
    }

    private int dummyShopHeaderY() {
        return dummyCurrentRoleY() + 12;
    }

    private int dummyShopListTop() {
        return dummyShopHeaderY() + 12;
    }

    private int dummyShopListHeight() {
        int size = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                ? AdminPanelDummyClient.shop().size() : 0;
        int avatarBlock = dummyShowsShopAvatars()
                ? 6 + 12 + Math.max(12, dummyAvatarListHeightFixed()) : 0;
        int available = contentY + contentH - dummyShopListTop() - avatarBlock;
        if (size <= 0) {
            return Math.max(12, Math.min(available, 12));
        }
        return Math.max(ROLE_ROW_H, available);
    }

    private int dummyRoleBarY() {
        return contentY + 16;
    }

    private boolean dummyShowsShopAvatars() {
        return selectedDummyId != null
                && AdminPanelDummyClient.matchesInfo(selectedDummyId)
                && DummyShopAvatarRoles.usesShopAvatars(AdminPanelDummyClient.roleId());
    }

    private int dummyAvatarHeaderY() {
        return dummyShopListTop() + dummyShopListHeight() + 6;
    }

    private int dummyAvatarListTop() {
        if (!dummyShowsShopAvatars()) {
            return dummyShopListTop() + dummyShopListHeight();
        }
        return dummyAvatarHeaderY() + 12;
    }

    private int dummyAvatarCols() {
        return Math.max(1, (dummyRightW() - 2) / (DUMMY_AVATAR + DUMMY_AVATAR_GAP));
    }

    private int dummyAvatarRowH() {
        return DUMMY_AVATAR + DUMMY_AVATAR_GAP;
    }

    private int dummyAvatarListHeightFixed() {
        int size = dummyAvatarTargets().size();
        if (size <= 0) {
            return 12;
        }
        int rows = (size + dummyAvatarCols() - 1) / dummyAvatarCols();
        return Math.min(dummyAvatarRowH() * 2, rows * dummyAvatarRowH());
    }

    private int dummyAvatarListHeight() {
        if (!dummyShowsShopAvatars()) {
            return 0;
        }
        return dummyAvatarListHeightFixed();
    }

    private List<PlayerInfo> dummyAvatarTargets() {
        List<PlayerInfo> targets = new ArrayList<>();
        if (minecraft == null || minecraft.getConnection() == null || selectedDummyId == null) {
            return targets;
        }
        for (PlayerInfo info : minecraft.getConnection().getListedOnlinePlayers()) {
            if (info == null || info.getProfile() == null) {
                continue;
            }
            UUID id = info.getProfile().getId();
            if (id == null || id.equals(selectedDummyId)) {
                continue;
            }
            if (info.getGameMode() != GameType.ADVENTURE) {
                continue;
            }
            targets.add(info);
        }
        targets.sort(Comparator.comparing(
                info -> info.getProfile().getName() == null ? "" : info.getProfile().getName(),
                String.CASE_INSENSITIVE_ORDER));
        return targets;
    }

    private int dummyRoleListTop() {
        return dummyRoleBarY() + FACTION_H + 16;
    }

    private int dummyApplyY() {
        return contentY + contentH - APPLY_H;
    }

    private int dummyRoleListHeight() {
        return Math.max(1, dummyApplyY() - 6 - dummyRoleListTop());
    }

    /** 中栏：参与 / 技能 / 当前身份 / 商店 / 头像。 */
    private void renderDummyControls(GuiGraphics g, int mouseX, int mouseY) {
        int x = dummyRightX();
        int w = dummyRightW();
        boolean participating = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                && AdminPanelDummyClient.participating();
        drawActionButton(g, mouseX, mouseY, x, dummyParticipateY(), w, true,
                participating
                        ? "screen.qihai.admin_panel.training_dummy.participate.on"
                        : "screen.qihai.admin_panel.training_dummy.participate.off",
                participating ? 0xAA3A6A3A : 0xAA6A2A2A,
                participating ? 0x882A5A42 : 0x885A2A2A,
                participating ? GREEN : RED);
        boolean locked = !AdminPanelDummyClient.matchesInfo(selectedDummyId)
                || AdminPanelDummyClient.locked();
        drawActionButton(g, mouseX, mouseY, x, dummyLockY(), w, true,
                locked
                        ? "screen.qihai.admin_panel.training_dummy.lock.on"
                        : "screen.qihai.admin_panel.training_dummy.lock.off",
                locked ? 0xAA6A4A2A : 0xAA3A5A6A,
                locked ? 0x885A3A1A : 0x882A4A5A,
                locked ? 0xFFC8A07A : 0xFF7AA0C8);
        renderDummyClickControls(g, mouseX, mouseY);
        int skillY = dummySkillY();
        int half = dummySkillHalfW();
        drawActionButton(g, mouseX, mouseY, x, skillY, half, true,
                "screen.qihai.admin_panel.training_dummy.use_skill",
                0xAA3A4A6A, 0x882A3A52, 0xFF7AA0C8);
        drawActionButton(g, mouseX, mouseY, dummySkillShiftX(), skillY, half, true,
                "screen.qihai.admin_panel.training_dummy.use_skill_shift",
                0xAA5A4A2A, 0x884A3A1A, 0xFFC8A07A);
        drawActionButton(g, mouseX, mouseY, x, dummyExitY(), w, true,
                "screen.qihai.admin_panel.training_dummy.exit",
                0xAA6A2A2A, 0x885A1A1A, RED);
        Component currentRoleLabel = Component.translatable("screen.qihai.admin_panel.training_dummy.current_role");
        g.drawString(font, currentRoleLabel, x, dummyCurrentRoleY(), MUTED, false);
        if (AdminPanelDummyClient.matchesInfo(selectedDummyId)) {
            drawRoleIdLabel(g, parseRoleId(AdminPanelDummyClient.roleId()),
                    x + font.width(currentRoleLabel) + 6, dummyCurrentRoleY(),
                    "screen.qihai.admin_panel.training_dummy.role.none");
        }
        renderDummyShop(g, mouseX, mouseY);
        renderDummyAvatars(g, mouseX, mouseY);
    }

    private void renderDummyClickControls(GuiGraphics g, int mouseX, int mouseY) {
        int x = dummyRightX();
        int w = dummyRightW();
        int intervalY = dummyClickIntervalY();
        int btnW = dummyClickIntervalBtnW();
        int modeW = dummyClickModeW();
        int minusX = x;
        int valueX = minusX + btnW + 2;
        int valueW = Math.max(28, w - btnW * 2 - modeW - 8);
        int plusX = valueX + valueW + 2;
        int modeX = plusX + btnW + 4;
        drawActionButton(g, mouseX, mouseY, minusX, intervalY, btnW, true,
                "screen.qihai.admin_panel.training_dummy.click.interval_minus",
                0xAA3A4A5A, 0x882A3A4A, 0xFF7AA0C8);
        boolean valueHover = mouseX >= valueX && mouseX < valueX + valueW
                && mouseY >= intervalY && mouseY < intervalY + APPLY_H;
        g.fill(valueX, intervalY, valueX + valueW, intervalY + APPLY_H, valueHover ? 0xAA3A4A5A : 0x882A3A4A);
        g.renderOutline(valueX, intervalY, valueW, APPLY_H, valueHover ? GOLD : BORDER);
        g.drawCenteredString(font, Component.translatable(
                        "screen.qihai.admin_panel.training_dummy.click.interval", dummyClickIntervalSec),
                valueX + valueW / 2, intervalY + Math.max(2, (APPLY_H - 8) / 2), TEXT);
        drawActionButton(g, mouseX, mouseY, plusX, intervalY, btnW, true,
                "screen.qihai.admin_panel.training_dummy.click.interval_plus",
                0xAA3A4A5A, 0x882A3A4A, 0xFF7AA0C8);
        drawActionButton(g, mouseX, mouseY, modeX, intervalY, modeW, true,
                dummyClickRepeatMode
                        ? "screen.qihai.admin_panel.training_dummy.click.mode_repeat"
                        : "screen.qihai.admin_panel.training_dummy.click.mode_once",
                dummyClickRepeatMode ? 0xAA5A4A2A : 0xAA3A5A4A,
                dummyClickRepeatMode ? 0x884A3A1A : 0x882A4A3A,
                dummyClickRepeatMode ? 0xFFC8A07A : GREEN);
        int clickY = dummyClickY();
        int half = dummySkillHalfW();
        drawActionButton(g, mouseX, mouseY, x, clickY, half, true,
                dummyLeftRepeating
                        ? "screen.qihai.admin_panel.training_dummy.click.left_stop"
                        : "screen.qihai.admin_panel.training_dummy.click.left",
                dummyLeftRepeating ? 0xAA6A3A3A : 0xAA3A4A6A,
                dummyLeftRepeating ? 0x885A2A2A : 0x882A3A52,
                dummyLeftRepeating ? RED : 0xFF7AA0C8);
        drawActionButton(g, mouseX, mouseY, dummySkillShiftX(), clickY, half, true,
                dummyRightRepeating
                        ? "screen.qihai.admin_panel.training_dummy.click.right_stop"
                        : "screen.qihai.admin_panel.training_dummy.click.right",
                dummyRightRepeating ? 0xAA6A3A3A : 0xAA5A4A2A,
                dummyRightRepeating ? 0x885A2A2A : 0x884A3A1A,
                dummyRightRepeating ? RED : 0xFFC8A07A);
    }

    /** 右栏：阵营 + 身份列表 + 应用。 */
    private void renderDummyRolePicker(GuiGraphics g, int mouseX, int mouseY) {
        int x = dummyRoleColX();
        int w = dummyRoleColW();
        if (selectedDummyId == null) {
            drawFittedCentered(g,
                    Component.translatable("screen.qihai.admin_panel.training_dummy.select"),
                    x, contentY + contentH / 2 - 6, w, 12, MUTED, mouseX, mouseY);
            return;
        }
        int barY = dummyRoleBarY();
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.role")
                        .withStyle(ChatFormatting.BOLD),
                x, barY - 12, TEXT, false);
        renderFactionBar(g, mouseX, mouseY, x, barY, w);
        int listTop = dummyRoleListTop();
        int listH = dummyRoleListHeight();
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
            boolean selected = selectedRoleId != null && selectedRoleId.equals(rr.role.identifier());
            boolean hover = mouseX >= x && mouseX < x + w
                    && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                    && mouseY >= listTop && mouseY < listTop + listH;
            int roleColor = rr.role.color() | 0xFF000000;
            int rowBg = selected
                    ? blendColors(0xFF1A1008, roleColor, 0.40F)
                    : hover ? blendColors(0xFF1A1008, roleColor, 0.22F) : 0x221A1008;
            g.fill(x, rowY, x + w, rowY + ROLE_ROW_H - 2, rowBg);
            g.fill(x, rowY, x + 3, rowY + ROLE_ROW_H - 2, roleColor);
            drawFittedLeft(g, RoleUtils.getRoleName(rr.role), x + 8, rowY + 6,
                    Math.max(12, w - SCROLL_W - 10), selected ? TEXT : 0xFFC8B898, false, mouseX, mouseY, 10);
        }
        g.disableScissor();
        renderScrollbar(g, x + w - SCROLL_W, listTop, listH, dummyRoleScroll, dummyRoleMaxScroll);
        boolean canApply = selectedRoleId != null;
        drawActionButton(g, mouseX, mouseY, x, dummyApplyY(), w, canApply,
                "screen.qihai.admin_panel.training_dummy.apply_role", 0xAA3A6A3A, 0x882A5A42, GREEN);
    }

    private void renderDummyShop(GuiGraphics g, int mouseX, int mouseY) {
        int x = dummyRightX();
        int w = dummyRightW();
        int headerY = dummyShopHeaderY();
        boolean hasInfo = AdminPanelDummyClient.matchesInfo(selectedDummyId);
        List<AdminPanelDummyInfoSyncS2CPayload.ShopItem> items =
                hasInfo ? AdminPanelDummyClient.shop() : List.of();
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.shop.coins",
                hasInfo ? AdminPanelDummyClient.coins() : 0), x, headerY, TEXT, false);
        int listTop = dummyShopListTop();
        int listH = dummyShopListHeight();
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

    private boolean clickDummyShop(double mouseX, double mouseY) {
        if (!AdminPanelDummyClient.matchesInfo(selectedDummyId)) {
            return false;
        }
        List<AdminPanelDummyInfoSyncS2CPayload.ShopItem> items = AdminPanelDummyClient.shop();
        if (items.isEmpty()) {
            return false;
        }
        int x = dummyRightX();
        int w = dummyRightW();
        int listTop = dummyShopListTop();
        int listH = dummyShopListHeight();
        int ry = listTop - dummyShopScroll;
        for (int i = 0; i < items.size(); i++) {
            int rowY = ry + i * ROLE_ROW_H;
            if (mouseX >= x && mouseX < x + w
                    && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                    && mouseY >= listTop && mouseY < listTop + listH) {
                ClientPlayNetworking.send(new AdminPanelDummyBuyShopC2SPayload(selectedDummyId, i));
                playClick();
                return true;
            }
        }
        return false;
    }

    private void renderDummyAvatars(GuiGraphics g, int mouseX, int mouseY) {
        if (!dummyShowsShopAvatars()) {
            dummyAvatarMaxScroll = 0;
            dummyAvatarScroll = 0;
            return;
        }
        int x = dummyRightX();
        int w = dummyRightW();
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.avatar"),
                x, dummyAvatarHeaderY(), MUTED, false);
        List<PlayerInfo> targets = dummyAvatarTargets();
        int listTop = dummyAvatarListTop();
        int listH = dummyAvatarListHeight();
        if (targets.isEmpty()) {
            g.drawString(font, Component.translatable("screen.qihai.admin_panel.training_dummy.avatar.empty"),
                    x, listTop + 2, MUTED, false);
            dummyAvatarMaxScroll = 0;
            dummyAvatarScroll = 0;
            return;
        }
        int cols = dummyAvatarCols();
        int rowH = dummyAvatarRowH();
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
            ResourceLocation skin = info.getSkin() != null ? info.getSkin().texture() : steveSkin();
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
                g.renderTooltip(font, Component.literal(info.getProfile().getName()), mouseX, mouseY);
            }
        }
        g.disableScissor();
        renderScrollbar(g, x + w - SCROLL_W, listTop, listH, dummyAvatarScroll, dummyAvatarMaxScroll);
    }

    private boolean clickDummyAvatars(double mouseX, double mouseY) {
        if (!dummyShowsShopAvatars()) {
            return false;
        }
        List<PlayerInfo> targets = dummyAvatarTargets();
        if (targets.isEmpty()) {
            return false;
        }
        int x = dummyRightX();
        int listTop = dummyAvatarListTop();
        int listH = dummyAvatarListHeight();
        int cols = dummyAvatarCols();
        int rowH = dummyAvatarRowH();
        for (int i = 0; i < targets.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int ax = x + col * (DUMMY_AVATAR + DUMMY_AVATAR_GAP);
            int ay = listTop - dummyAvatarScroll + row * rowH;
            if (mouseX >= ax && mouseX < ax + DUMMY_AVATAR
                    && mouseY >= ay && mouseY < ay + DUMMY_AVATAR
                    && mouseY >= listTop && mouseY < listTop + listH) {
                UUID targetId = targets.get(i).getProfile().getId();
                if (dummySwapperFirst == null) {
                    dummySwapperFirst = targetId;
                } else if (dummySwapperFirst.equals(targetId)) {
                    dummySwapperFirst = null;
                } else {
                    dummySwapperFirst = null;
                }
                ClientPlayNetworking.send(new AdminPanelDummySelectAvatarC2SPayload(selectedDummyId, targetId));
                playClick();
                return true;
            }
        }
        return false;
    }

    private static ResourceLocation parseRoleId(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return ResourceLocation.tryParse(id);
    }

    private void drawDummyNavButton(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w, int h,
                                    String labelKey) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        g.fill(x, y, x + w, y + h, hover ? 0xAA5A4020 : 0x88503018);
        g.renderOutline(x, y, w, h, hover ? GOLD : BORDER);
        g.drawCenteredString(font, Component.translatable(labelKey), x + w / 2, y + Math.max(2, (h - 8) / 2), TEXT);
    }

    private boolean hitDummyNav(double mouseX, double mouseY, int x) {
        int y = dummyNavY();
        int w = dummyNavW();
        int h = Math.max(dummyNavW(), dummySlotSize());
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private boolean hitDummyInvRow(double mouseX, double mouseY) {
        int y = dummyInvRowY();
        int h = dummySlotSize() + 12;
        return mouseX >= dummyRightX() && mouseX < dummyRightX() + dummyRightW()
                && mouseY >= y && mouseY < y + h;
    }

    private void cycleDummyHotbar(int delta) {
        int current = AdminPanelDummyClient.matchesInfo(selectedDummyId)
                ? AdminPanelDummyClient.selectedSlot() : dummyInvPage;
        selectDummyHotbar(Math.floorMod(current + delta, TrainingDummyEntity.HOTBAR_SIZE));
    }

    private void selectDummyHotbar(int slot) {
        if (selectedDummyId == null) {
            return;
        }
        dummyInvPage = Mth.clamp(slot, 0, TrainingDummyEntity.HOTBAR_SIZE - 1);
        AdminPanelDummyClient.setSelectedSlot(dummyInvPage);
        ClientPlayNetworking.send(new AdminPanelDummySelectSlotC2SPayload(selectedDummyId, dummyInvPage));
    }

    private void requestDummyInfoRefresh() {
        if (selectedDummyId == null) {
            return;
        }
        if (minecraft != null && minecraft.level != null) {
            lastDummyInfoRefreshGameTime = minecraft.level.getGameTime();
        }
        ClientPlayNetworking.send(new AdminPanelDummyInfoRefreshC2SPayload(selectedDummyId));
    }

    private boolean clickTrainingDummyPage(double mouseX, double mouseY) {
        int leftW = dummyLeftW();
        int listTop = dummyListTop();
        int listH = dummyListHeight();
        List<AdminPanelDummySyncS2CPayload.Entry> entries = AdminPanelDummyClient.entries();
        int y = listTop - dummyScroll;
        for (int i = 0; i < entries.size(); i++) {
            int rowY = y + i * ROW_H;
            if (mouseX >= contentX && mouseX < contentX + leftW - SCROLL_W - 2
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= listTop && mouseY < listTop + listH) {
                selectedDummyId = entries.get(i).id();
                dummySpawnFormOpen = false;
                layoutDummyNameBox();
                dummyInvPage = 0;
                dummyRoleScroll = 0;
                dummyShopScroll = 0;
                dummyAvatarScroll = 0;
                dummySwapperFirst = null;
                dummyLeftRepeating = false;
                dummyRightRepeating = false;
                requestDummyInfoRefresh();
                playClick();
                return true;
            }
        }
        if (hitDummySpawnToggle(mouseX, mouseY)) {
            dummySpawnFormOpen = !dummySpawnFormOpen;
            layoutDummyNameBox();
            playClick();
            return true;
        }
        if (selectedDummyId != null) {
            if (hitDummyNav(mouseX, mouseY, dummyPrevX())) {
                cycleDummyHotbar(-1);
                playClick();
                return true;
            }
            if (hitDummyNav(mouseX, mouseY, dummyNextX())) {
                cycleDummyHotbar(1);
                playClick();
                return true;
            }
            int slot = dummySlotSize();
            int slotsX = dummySlotsX();
            int rowY = dummyInvRowY();
            for (int i = 0; i < TrainingDummyEntity.HOTBAR_SIZE; i++) {
                int sx = slotsX + i * slot;
                if (mouseX >= sx && mouseX < sx + slot
                        && mouseY >= rowY && mouseY < rowY + slot) {
                    selectDummyHotbar(i);
                    playClick();
                    return true;
                }
            }
            if (hitActionButton(mouseX, mouseY, dummyRightX(), dummyParticipateY(), dummyRightW())) {
                boolean next = !(AdminPanelDummyClient.matchesInfo(selectedDummyId)
                        && AdminPanelDummyClient.participating());
                ClientPlayNetworking.send(new AdminPanelDummyParticipateC2SPayload(selectedDummyId, next));
                playClick();
                return true;
            }
            if (hitActionButton(mouseX, mouseY, dummyRightX(), dummyLockY(), dummyRightW())) {
                boolean next = !(AdminPanelDummyClient.matchesInfo(selectedDummyId)
                        && AdminPanelDummyClient.locked());
                ClientPlayNetworking.send(new AdminPanelDummyLockC2SPayload(selectedDummyId, next));
                playClick();
                return true;
            }
            if (clickDummyClickControls(mouseX, mouseY)) {
                return true;
            }
            int skillY = dummySkillY();
            int half = dummySkillHalfW();
            if (hitActionButton(mouseX, mouseY, dummyRightX(), skillY, half)) {
                ClientPlayNetworking.send(new AdminPanelDummyUseSkillC2SPayload(selectedDummyId, false));
                playClick();
                return true;
            }
            if (hitActionButton(mouseX, mouseY, dummySkillShiftX(), skillY, half)) {
                ClientPlayNetworking.send(new AdminPanelDummyUseSkillC2SPayload(selectedDummyId, true));
                playClick();
                return true;
            }
            if (hitActionButton(mouseX, mouseY, dummyRightX(), dummyExitY(), dummyRightW())) {
                ClientPlayNetworking.send(new AdminPanelDummyRemoveC2SPayload(selectedDummyId));
                playClick();
                return true;
            }
            if (clickDummyShop(mouseX, mouseY)) {
                return true;
            }
            if (clickDummyAvatars(mouseX, mouseY)) {
                return true;
            }
            if (clickDummyFaction(mouseX, mouseY)) {
                return true;
            }
            int roleTop = dummyRoleListTop();
            int roleH = dummyRoleListHeight();
            int ry = roleTop - dummyRoleScroll;
            int rx = dummyRoleColX();
            int rw = dummyRoleColW();
            for (int i = 0; i < visibleRoleRows.size(); i++) {
                RoleRow rr = visibleRoleRows.get(i);
                int roleRowY = ry + i * ROLE_ROW_H;
                if (mouseX >= rx && mouseX < rx + rw
                        && mouseY >= roleRowY && mouseY < roleRowY + ROLE_ROW_H - 2
                        && mouseY >= roleTop && mouseY < roleTop + roleH) {
                    selectedRoleId = rr.role.identifier();
                    playClick();
                    return true;
                }
            }
            if (selectedRoleId != null
                    && hitActionButton(mouseX, mouseY, dummyRoleColX(), dummyApplyY(), dummyRoleColW())) {
                ClientPlayNetworking.send(new AdminPanelDummyChangeRoleC2SPayload(
                        selectedDummyId, selectedRoleId.toString()));
                playClick();
                return true;
            }
        }
        if (!isDummySpawnFormVisible()) {
            return false;
        }
        String typed = dummyNameBox != null ? dummyNameBox.getValue() : dummyName;
        String name = TrainingDummyEntity.sanitizeName(typed);
        if (name.isEmpty()) {
            name = TrainingDummySkin.DEFAULT_NAME;
        }
        dummyName = name;
        if (!hitActionButton(mouseX, mouseY, spawnDummyButtonX(), spawnDummyButtonY(), spawnDummyButtonW())) {
            return false;
        }
        ClientPlayNetworking.send(new AdminPanelSpawnDummyC2SPayload(name));
        playClick();
        return true;
    }

    private boolean hitDummySpawnToggle(double mouseX, double mouseY) {
        int x = dummySpawnToggleX();
        int y = dummySpawnToggleY();
        int w = dummySpawnToggleW();
        int h = dummySpawnToggleH();
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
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
            drawFittedCentered(g, label, x, tabBarY, w, TAB_BAR_H, selected ? TEXT : MUTED, mouseX, mouseY);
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
            if (AdminPanelAuthClient.isAuthorized(row.name)) {
                rowBg = blendColors(rowBg, 0x332A5A42, 0.55F);
            }
            g.fill(contentX, rowY, contentX + contentW, rowY + ROW_H - 4, rowBg);
            g.fill(contentX, rowY + ROW_H - 5, contentX + contentW, rowY + ROW_H - 4, 0x20FFFFFF);

            int faceX = contentX + 6;
            int faceY = rowY + (ROW_H - 4 - FACE) / 2;
            PlayerFaceRenderer.draw(g, row.skin, faceX, faceY, FACE);

            int nameX = faceX + FACE + 8;
            int toggleX = contentX + contentW - TOGGLE_W - 6;
            int textMaxW = Math.max(20, toggleX - nameX - 6);
            drawFittedLeft(g, Component.literal(row.name), nameX, rowY + 8, textMaxW, TEXT, false,
                    mouseX, mouseY, 10);
            Component status = row.owner
                    ? Component.translatable("screen.qihai.admin_panel.status.owner").withStyle(ChatFormatting.GOLD)
                    : AdminPanelAuthClient.isAuthorized(row.name)
                    ? Component.translatable("screen.qihai.admin_panel.status.allowed").withStyle(ChatFormatting.GREEN)
                    : Component.translatable("screen.qihai.admin_panel.status.denied").withStyle(ChatFormatting.RED);
            drawFittedLeft(g, status, nameX, rowY + 20, textMaxW, MUTED, false, mouseX, mouseY, 10);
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

    private void renderRoleChangePage(GuiGraphics g, int mouseX, int mouseY) {
        int leftW = (int) (contentW * 0.42F);
        int rightX = contentX + leftW + GAP;
        int rightW = contentW - leftW - GAP;
        int listH = contentH - APPLY_H - 6;

        if (isPrebookTab()) {
            if (AdminPanelPrebookClient.isGameRunning()) {
                drawFittedCentered(g,
                        Component.translatable("screen.qihai.admin_panel.prebook.in_game"),
                        contentX, panelY + 16, contentW, 12, RED, mouseX, mouseY);
            }
        } else if (!AdminPanelRoleClient.isGameRunning()) {
            drawFittedCentered(g,
                    Component.translatable("screen.qihai.admin_panel.roles.not_in_game"),
                    contentX, panelY + 16, contentW, 12, RED, mouseX, mouseY);
        }

        // 左侧玩家（搜索框由 EditBox 自行绘制）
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
            boolean selected = row.name.equals(selectedPlayerName);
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
            PlayerFaceRenderer.draw(g, row.skin, faceX, faceY, FACE);
            int nameX = faceX + FACE + 6;
            int rowTextMaxW = Math.max(16, contentX + leftW - SCROLL_W - 4 - nameX);
            drawFittedLeft(g, Component.literal(row.name), nameX, rowY + 6, rowTextMaxW, TEXT, false,
                    mouseX, mouseY, 10);
            if (isPrebookTab() && prebookModifiers) {
                drawPrebookModifierLabel(g, row.name, nameX, rowY + 18, rowTextMaxW, mouseX, mouseY);
            } else if (isPrebookTab()) {
                drawPrebookRoleLabel(g, row.name, nameX, rowY + 18, rowTextMaxW, mouseX, mouseY);
            } else {
                drawCurrentRoleLabel(g, row.name, nameX, rowY + 18, rowTextMaxW, mouseX, mouseY);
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
            renderFactionBar(g, mouseX, mouseY, rightX, factionBarY(), rightW);
            renderRoleList(g, mouseX, mouseY, rightX, rightW);
        }

        // 撤销 / 应用 / 再次应用 /（预定页）清除
        ActionBarLayout bar = actionBarLayout();
        drawActionButton(g, mouseX, mouseY, bar.undoX, bar.btnY, bar.undoW,
                AdminPanelHistoryClient.canUndo(),
                "screen.qihai.admin_panel.history.undo", 0xAA6A5A2A, 0x885A4A22, 0xFFC9A227);
        drawActionButton(g, mouseX, mouseY, bar.applyX, bar.btnY, bar.applyW,
                bar.canApply,
                bar.applyKey, 0xAA3A6A3A, 0x882A5A42, GREEN);
        drawActionButton(g, mouseX, mouseY, bar.reapplyX, bar.btnY, bar.reapplyW,
                AdminPanelHistoryClient.canReapply(),
                "screen.qihai.admin_panel.history.reapply", 0xAA3A5A6A, 0x882A4A5A, 0xFF5EB7D8);
        if (bar.prebook) {
            drawActionButton(g, mouseX, mouseY, bar.clearX, bar.btnY, bar.clearW,
                    bar.canClear,
                    bar.clearKey, 0xAA6A2A2A, 0x885A2A2A, RED);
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
        drawFittedCentered(g, Component.translatable(key), x, y, w, FACTION_H, selected ? TEXT : MUTED, mouseX, mouseY);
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
            boolean selected = selectedRoleId != null && selectedRoleId.equals(rr.role.identifier());
            boolean hover = mouseX >= rightX && mouseX < rightX + rightW
                    && mouseY >= rowY && mouseY < rowY + ROLE_ROW_H - 2
                    && mouseY >= roleTop && mouseY < roleTop + roleH;
            String bookedBy = isPrebookTab()
                    ? AdminPanelPrebookClient.findHolderOfRole(rr.role.identifier())
                    : null;
            boolean takenByOther = bookedBy != null
                    && (selectedPlayerName == null || !bookedBy.equals(selectedPlayerName));
            int roleColor = rr.role.color() | 0xFF000000;
            int rowBg = selected
                    ? blendColors(0xFF1A1008, roleColor, 0.40F)
                    : hover ? blendColors(0xFF1A1008, roleColor, 0.22F) : 0x221A1008;
            if (takenByOther) {
                rowBg = 0x33100808;
            }
            g.fill(rightX, rowY, rightX + rightW, rowY + ROLE_ROW_H - 2, rowBg);
            g.fill(rightX, rowY, rightX + 3, rowY + ROLE_ROW_H - 2, roleColor);
            Component name = RoleUtils.getRoleName(rr.role);
            if (takenByOther) {
                name = Component.translatable("screen.qihai.admin_panel.prebook.role_taken_label",
                        name, bookedBy);
            }
            int textColor = takenByOther ? MUTED : (selected ? TEXT : 0xFFC8B898);
            drawFittedLeft(g, name, rightX + 8, rowY + 6, Math.max(12, rightW - 12), textColor, false,
                    mouseX, mouseY, 10);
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
            drawFittedLeft(g, modifier.getName(), rightX + 8, rowY + 6, Math.max(12, rightW - 12),
                    selected ? TEXT : 0xFFC8B898, false, mouseX, mouseY, 10);
        }
        g.disableScissor();
        renderScrollbar(g, rightX + rightW + 2, roleTop, roleH, roleListScroll, roleListMaxScroll);
        if (!modifierRows.isEmpty() && visibleModifiers.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.prebook.modifier_empty"),
                    rightX + rightW / 2, roleTop + roleH / 2, MUTED);
        }
    }

    private int[] factionButtonWidths(int totalW, int gap) {
        Faction[] factions = Faction.values();
        int[] ideal = new int[factions.length];
        for (int i = 0; i < factions.length; i++) {
            ideal[i] = font.width(Component.translatable(factions[i].labelKey)) + 8;
        }
        return AdminPanelLayout.distributeWidths(totalW, gap, ideal, true);
    }

    private void renderFactionBar(GuiGraphics g, int mouseX, int mouseY, int x, int y, int totalW) {
        Faction[] factions = Faction.values();
        int gap = 2;
        int[] widths = factionButtonWidths(totalW, gap);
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
            drawFittedCentered(g, Component.translatable(faction.labelKey),
                    bx, y, w, FACTION_H, selected ? TEXT : MUTED, mouseX, mouseY);
            bx += w + gap;
        }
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

    private boolean clickFaction(double mouseX, double mouseY) {
        int x = roleColumnX();
        int y = factionBarY();
        int totalW = roleColumnW();
        Faction[] factions = Faction.values();
        int gap = 2;
        int[] widths = factionButtonWidths(totalW, gap);
        int bx = x;
        for (int i = 0; i < factions.length; i++) {
            int w = widths[i];
            if (mouseX >= bx && mouseX < bx + w && mouseY >= y && mouseY < y + FACTION_H) {
                if (selectedFaction != i) {
                    selectedFaction = i;
                    roleListScroll = 0;
                    applyRoleFilter();
                    playClick();
                }
                return true;
            }
            bx += w + gap;
        }
        return false;
    }

    private boolean clickDummyFaction(double mouseX, double mouseY) {
        int x = dummyRoleColX();
        int y = dummyRoleBarY();
        int totalW = dummyRoleColW();
        Faction[] factions = Faction.values();
        int gap = 2;
        int[] widths = factionButtonWidths(totalW, gap);
        int bx = x;
        for (int i = 0; i < factions.length; i++) {
            int w = widths[i];
            if (mouseX >= bx && mouseX < bx + w && mouseY >= y && mouseY < y + FACTION_H) {
                if (selectedFaction != i) {
                    selectedFaction = i;
                    dummyRoleScroll = 0;
                    applyRoleFilter();
                    playClick();
                }
                return true;
            }
            bx += w + gap;
        }
        return false;
    }

    private void drawCurrentRoleLabel(GuiGraphics g, String playerName, int x, int y) {
        drawRoleIdLabel(g, AdminPanelRoleClient.getRoleId(playerName), x, y,
                "screen.qihai.admin_panel.roles.none");
    }

    private void drawCurrentRoleLabel(GuiGraphics g, String playerName, int x, int y,
                                      int maxW, int mouseX, int mouseY) {
        drawRoleIdLabel(g, AdminPanelRoleClient.getRoleId(playerName), x, y,
                "screen.qihai.admin_panel.roles.none", maxW, mouseX, mouseY);
    }

    private void drawPrebookRoleLabel(GuiGraphics g, String playerName, int x, int y,
                                      int maxW, int mouseX, int mouseY) {
        drawRoleIdLabel(g, AdminPanelPrebookClient.getBookedRoleId(playerName), x, y,
                "screen.qihai.admin_panel.prebook.none", maxW, mouseX, mouseY);
    }

    private void drawPrebookModifierLabel(GuiGraphics g, String playerName, int x, int y,
                                          int maxW, int mouseX, int mouseY) {
        ResourceLocation modId = AdminPanelPrebookClient.getBookedModifierId(playerName);
        if (modId == null) {
            drawFittedLeft(g, Component.translatable("screen.qihai.admin_panel.prebook.modifier_none"),
                    x, y, maxW, MUTED, false, mouseX, mouseY, 10);
            return;
        }
        SREModifier modifier = HMLModifiers.getModifier(modId);
        Component label = modifier != null ? modifier.getName() : Component.literal(modId.toString());
        int color = modifier != null ? (modifier.color() | 0xFF000000) : MUTED;
        drawFittedLeft(g, label, x, y, maxW, color, false, mouseX, mouseY, 10);
    }

    private void drawRoleIdLabel(GuiGraphics g, ResourceLocation roleId, int x, int y, String emptyKey) {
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

    private void drawRoleIdLabel(GuiGraphics g, ResourceLocation roleId, int x, int y, String emptyKey,
                                 int maxW, int mouseX, int mouseY) {
        if (roleId == null) {
            drawFittedLeft(g, Component.translatable(emptyKey), x, y, maxW, MUTED, false, mouseX, mouseY, 10);
            return;
        }
        SRERole role = TMMRoles.ROLES.get(roleId);
        Component label = role != null
                ? RoleUtils.getRoleName(role)
                : Component.literal(roleId.toString());
        int color = role != null ? (role.color() | 0xFF000000) : MUTED;
        drawFittedLeft(g, label, x, y, maxW, color, false, mouseX, mouseY, 10);
    }

    private float updateHover(int i, boolean hover) {
        float target = hover ? 1f : 0f;
        if (i < hoverAnims.length) {
            hoverAnims[i] += (target - hoverAnims[i]) * 0.22F;
            return hoverAnims[i];
        }
        return target;
    }

    private void drawToggle(GuiGraphics g, PlayerRow row, int rowY, int mouseX, int mouseY) {
        int tx = contentX + contentW - TOGGLE_W - 6;
        int ty = rowY + (ROW_H - 4 - TOGGLE_H) / 2;
        boolean allowed = AdminPanelAuthClient.isAuthorized(row.name);
        boolean hover = !row.owner && mouseX >= tx && mouseX < tx + TOGGLE_W
                && mouseY >= ty && mouseY < ty + TOGGLE_H;
        int bg = row.owner ? 0x66443322 : (allowed ? (hover ? 0xAA2A6A3A : 0x882A5A42) : (hover ? 0xAA6A2A2A : 0x885A2A2A));
        int border = row.owner ? MUTED : (hover ? GOLD : (allowed ? GREEN : RED));
        g.fill(tx, ty, tx + TOGGLE_W, ty + TOGGLE_H, bg);
        g.renderOutline(tx, ty, TOGGLE_W, TOGGLE_H, border);
        Component label = row.owner
                ? Component.translatable("screen.qihai.admin_panel.toggle.locked")
                : allowed
                ? Component.translatable("screen.qihai.admin_panel.toggle.on")
                : Component.translatable("screen.qihai.admin_panel.toggle.off");
        drawFittedCentered(g, label, tx, ty, TOGGLE_W, TOGGLE_H, row.owner ? MUTED : TEXT, mouseX, mouseY);
    }

    private void renderScrollbar(GuiGraphics g, int sx, int sy, int sh, int offset, int max) {
        if (max <= 0) {
            return;
        }
        g.fill(sx, sy, sx + SCROLL_W, sy + sh, 0x33000000);
        int thumbH = Math.max(18, sh * sh / (sh + max));
        int thumbY = sy + (int) ((sh - thumbH) * (offset / (float) max));
        g.fill(sx, thumbY, sx + SCROLL_W, thumbY + thumbH, GOLD);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (showAuditColumn()
                    && mouseX >= auditToggleX() && mouseX < auditToggleX() + AUDIT_TOGGLE_W
                    && mouseY >= auditToggleY() && mouseY < auditToggleY() + AUDIT_TOGGLE_H) {
                auditCollapsed = !auditCollapsed;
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
                        infoPlayerScroll = 0;
                        infoActionScroll = 0;
                        darkLeftScroll = 0;
                        darkRightScroll = 0;
                        dummyScroll = 0;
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
                            lastInfoRefreshGameTime = -1L;
                            if (selectedPlayerName != null) {
                                requestInfoRefresh();
                            }
                        } else if (i == Category.DARK_ROOM.ordinal()) {
                            refreshDarkRoomLists();
                        } else if (i == Category.TRAINING_DUMMY.ordinal()) {
                            lastDummyRefreshGameTime = minecraft != null && minecraft.level != null
                                    ? minecraft.level.getGameTime() : -1L;
                            ClientPlayNetworking.send(new AdminPanelDummyRefreshC2SPayload());
                        }
                        playClick();
                    }
                    return true;
                }
            }
            if (selectedCatIdx == Category.PLAYERS.ordinal()) {
                return clickAuthToggle(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isInfoTab()) {
                return clickInfoPage(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isRolePickerTab()) {
                return clickRolePage(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isInGameTab()) {
                return clickInGameControlPage(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isDarkRoomTab()) {
                return clickDarkRoomPage(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
            }
            if (isTrainingDummyTab()) {
                return clickTrainingDummyPage(mouseX, mouseY) || super.mouseClicked(mouseX, mouseY, button);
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
            if (!row.owner
                    && mouseX >= tx && mouseX < tx + TOGGLE_W
                    && mouseY >= ty && mouseY < ty + TOGGLE_H
                    && mouseY >= listTop && mouseY < listTop + listH) {
                boolean next = !AdminPanelAuthClient.isAuthorized(row.name);
                ClientPlayNetworking.send(new AdminPanelAuthToggleC2SPayload(row.name, next));
                playClick();
                return true;
            }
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
        if (!pickingModifier && clickFaction(mouseX, mouseY)) {
            return true;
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
                selectedPlayerName = row.name;
                if (pickingModifier) {
                    if (prebook) {
                        ResourceLocation current = AdminPanelPrebookClient.getBookedModifierId(row.name);
                        if (current != null) {
                            selectedModifierId = current;
                        }
                    }
                } else {
                    ResourceLocation current = prebook
                            ? AdminPanelPrebookClient.getBookedRoleId(row.name)
                            : AdminPanelRoleClient.getRoleId(row.name);
                    if (current != null) {
                        selectedRoleId = current;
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
                selectedRoleId = rr.role.identifier();
                playClick();
                return true;
            }
        }
        return false;
    }

    private static final int INFO_SLOT = 18;
    private static final int INFO_ACTION_ROW = 12;
    private static final int INFO_BTN_W = 34;
    private static final int INFO_BTN_H = 16;

    private void requestInfoRefresh() {
        if (selectedPlayerName == null || selectedPlayerName.isBlank()) {
            return;
        }
        ClientPlayNetworking.send(new AdminPanelInfoRefreshC2SPayload(selectedPlayerName));
        if (minecraft != null && minecraft.level != null) {
            lastInfoRefreshGameTime = minecraft.level.getGameTime();
        }
    }

    private int infoLeftW() {
        if (contentW >= 420) {
            return Math.max(110, (int) (contentW * 0.22F));
        }
        return Math.max(64, (int) (contentW * 0.23F));
    }

    private int infoRightW() {
        if (contentW >= 420) {
            return Math.max(130, (int) (contentW * 0.26F));
        }
        return Math.max(76, (int) (contentW * 0.27F));
    }

    private int infoMidX() {
        return contentX + infoLeftW() + GAP;
    }

    private int infoMidW() {
        return Math.max(60, contentW - infoLeftW() - infoRightW() - GAP * 2);
    }

    private int infoRightX() {
        return infoMidX() + infoMidW() + GAP;
    }

    private int infoInvH() {
        return Math.max(78, Math.min(120, (int) (contentH * 0.62F)));
    }

    private int infoSlotSize(int midW) {
        int byW = Math.max(10, midW / 9);
        int byH = Math.max(10, (infoInvH() - 12 - 14) / 5);
        return Math.min(INFO_SLOT, Math.min(byW, byH));
    }

    private int infoActionTop() {
        return contentY + infoInvH() + 4;
    }

    private int infoActionH() {
        return Math.max(24, contentH - infoInvH() - 4);
    }

    private void renderInfoPage(GuiGraphics g, int mouseX, int mouseY) {
        int leftW = infoLeftW();
        int midX = infoMidX();
        int midW = infoMidW();
        int rightX = infoRightX();
        int rightW = infoRightW();
        int playerTop = infoPlayerListTop();
        int playerH = infoPlayerListHeight();

        infoPlayerMaxScroll = Math.max(0, visiblePlayerRows.size() * ROW_H - playerH);
        infoPlayerScroll = Mth.clamp(infoPlayerScroll, 0, infoPlayerMaxScroll);

        // 左侧玩家列表（搜索框由 EditBox 自行绘制）
        g.enableScissor(contentX, playerTop, contentX + leftW, playerTop + playerH);
        int y = playerTop - infoPlayerScroll;
        for (int i = 0; i < visiblePlayerRows.size(); i++) {
            PlayerRow row = visiblePlayerRows.get(i);
            int rowY = y + i * ROW_H;
            if (rowY + ROW_H < playerTop || rowY > playerTop + playerH) {
                continue;
            }
            boolean selected = row.name.equals(selectedPlayerName);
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
            PlayerFaceRenderer.draw(g, row.skin, faceX, faceY, faceSize);
            int nameX = faceX + faceSize + 5;
            int rowTextMaxW = Math.max(12, contentX + leftW - SCROLL_W - 4 - nameX);
            drawFittedLeft(g, Component.literal(row.name), nameX, rowY + 6, rowTextMaxW, TEXT, false,
                    mouseX, mouseY, 10);
            drawCurrentRoleLabel(g, row.name, nameX, rowY + 18, rowTextMaxW, mouseX, mouseY);
        }
        g.disableScissor();
        renderScrollbar(g, contentX + leftW - SCROLL_W - 1, playerTop, playerH, infoPlayerScroll, infoPlayerMaxScroll);
        if (!rows.isEmpty() && visiblePlayerRows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.roles.player_search.empty"),
                    contentX + leftW / 2, playerTop + playerH / 2, MUTED);
        }

        if (rows.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.empty"),
                    contentX + contentW / 2, contentY + contentH / 2, MUTED);
            return;
        }

        if (selectedPlayerName == null) {
            g.drawCenteredString(font, Component.translatable("screen.qihai.admin_panel.info.select_player"),
                    midX + midW / 2, contentY + contentH / 2, MUTED);
            return;
        }

        // 中间：物品栏
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.inventory"),
                midX, contentY, MUTED, false);
        renderInfoInventory(g, midX, contentY + 12, midW, mouseX, mouseY);

        // 中下：行为日志
        int actionTop = infoActionTop();
        int actionH = infoActionH();
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.actions"),
                midX, actionTop, MUTED, false);
        int listTop = actionTop + 12;
        int listH = Math.max(1, actionH - 12);
        List<String> actions = AdminPanelInfoClient.matches(selectedPlayerName)
                ? AdminPanelInfoClient.actions() : List.of();
        infoActionMaxScroll = Math.max(0, actions.size() * INFO_ACTION_ROW - listH);
        infoActionScroll = Mth.clamp(infoActionScroll, 0, infoActionMaxScroll);
        g.fill(midX, listTop, midX + midW, listTop + listH, 0x22000000);
        g.enableScissor(midX, listTop, midX + midW, listTop + listH);
        int ay = listTop - infoActionScroll;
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
        renderScrollbar(g, midX + midW - SCROLL_W, listTop, listH, infoActionScroll, infoActionMaxScroll);

        // 右侧：金币 / 理智
        renderInfoStats(g, rightX, rightW, mouseX, mouseY);
    }

    private void renderInfoInventory(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY) {
        List<AdminPanelInfoSyncS2CPayload.InvSlot> slots = AdminPanelInfoClient.matches(selectedPlayerName)
                ? AdminPanelInfoClient.inventory() : List.of();
        int slot = infoSlotSize(w);
        int gridW = slot * 9;
        int startX = x + Math.max(0, (w - gridW) / 2);

        // 盔甲 + 副手（36-39 盔甲，40 副手）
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
            drawInvSlot(g, sx, armorY, slot, slotAt(slots, 36 + i), mouseX, mouseY);
            drawFittedCentered(g, Component.translatable(armorKeys[i]),
                    sx, armorY + slot, slot, labelGap, 0xFF6A5A40, mouseX, mouseY);
        }
        int offX = startX + 5 * slot;
        drawInvSlot(g, offX, armorY, slot, slotAt(slots, 40), mouseX, mouseY);
        drawFittedCentered(g, Component.translatable("screen.qihai.admin_panel.info.slot.offhand"),
                offX, armorY + slot, slot, labelGap, 0xFF6A5A40, mouseX, mouseY);

        // 主背包 9x3（槽 9-35）
        int mainY = armorY + slot + labelGap;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int idx = 9 + row * 9 + col;
                drawInvSlot(g, startX + col * slot, mainY + row * slot, slot, slotAt(slots, idx), mouseX, mouseY);
            }
        }
        // 快捷栏（槽 0-8）
        int hotY = mainY + 3 * slot + (slot < 14 ? 2 : 4);
        for (int col = 0; col < 9; col++) {
            drawInvSlot(g, startX + col * slot, hotY, slot, slotAt(slots, col), mouseX, mouseY);
        }
    }

    private static AdminPanelInfoSyncS2CPayload.InvSlot slotAt(
            List<AdminPanelInfoSyncS2CPayload.InvSlot> slots, int index) {
        if (index < 0 || index >= slots.size()) {
            return null;
        }
        return slots.get(index);
    }

    private void drawInvSlot(GuiGraphics g, int x, int y, AdminPanelInfoSyncS2CPayload.InvSlot slot,
                             int mouseX, int mouseY) {
        drawInvSlot(g, x, y, INFO_SLOT, slot, mouseX, mouseY);
    }

    private void drawInvSlot(GuiGraphics g, int x, int y, int size, AdminPanelInfoSyncS2CPayload.InvSlot slot,
                             int mouseX, int mouseY) {
        drawInvSlot(g, x, y, size, slot, mouseX, mouseY, false);
    }

    private void drawInvSlot(GuiGraphics g, int x, int y, int size, AdminPanelInfoSyncS2CPayload.InvSlot slot,
                             int mouseX, int mouseY, boolean selected) {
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
            hoveredTooltip = Component.literal(slot.displayName() + " ×" + slot.count());
        }
    }

    private boolean infoStatsTwoRows(int w) {
        return w < 132;
    }

    private int infoCoinsBtnY(int w) {
        return infoStatsTwoRows(w) ? contentY + 42 : contentY + 60;
    }

    private int infoSanityHeaderY(int w) {
        return infoStatsTwoRows(w) ? contentY + 78 : contentY + 104;
    }

    private int infoSanityBtnY(int w) {
        return infoStatsTwoRows(w) ? contentY + 98 : contentY + 132;
    }

    private void renderInfoStats(GuiGraphics g, int x, int w, int mouseX, int mouseY) {
        boolean synced = AdminPanelInfoClient.matches(selectedPlayerName);
        int coins = synced ? AdminPanelInfoClient.coins() : 0;
        float sanity = synced ? AdminPanelInfoClient.sanity() : 1f;
        boolean moodOk = synced && AdminPanelInfoClient.moodEditable();
        boolean compact = infoStatsTwoRows(w);

        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.role"),
                x, contentY, MUTED, false);
        drawCurrentRoleLabel(g, selectedPlayerName, x, contentY + 10, w, mouseX, mouseY);

        int coinsY = compact ? contentY + 23 : contentY + 32;
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.coins"),
                x, coinsY, MUTED, false);
        g.drawString(font, Component.literal(String.valueOf(coins)).withStyle(ChatFormatting.GOLD),
                compact ? x + font.width(Component.translatable("screen.qihai.admin_panel.info.coins")) + 4 : x,
                compact ? coinsY : contentY + 44, TEXT, false);
        drawStatButtons(g, x, infoCoinsBtnY(w), w, mouseX, mouseY, true, true);

        int sanityY = infoSanityHeaderY(w);
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.info.sanity"),
                x, sanityY, MUTED, false);
        String sanityText = moodOk
                ? String.format("%.0f%%", sanity * 100f)
                : Component.translatable("screen.qihai.admin_panel.info.sanity.na").getString();
        drawFittedLeft(g, Component.literal(sanityText),
                compact ? x + font.width(Component.translatable("screen.qihai.admin_panel.info.sanity")) + 4 : x,
                compact ? sanityY : sanityY + 12,
                compact ? Math.max(16, w - font.width(Component.translatable("screen.qihai.admin_panel.info.sanity")) - 4) : w,
                TEXT, false, mouseX, mouseY, 10);
        drawStatButtons(g, x, infoSanityBtnY(w), w, mouseX, mouseY, false, moodOk);

        int hintY = compact ? infoSanityBtnY(w) + 32 : contentY + 172;
        if (hintY + 12 <= contentY + contentH) {
            g.drawWordWrap(font, Component.translatable("screen.qihai.admin_panel.info.stats_hint"),
                    x, hintY, w, MUTED);
        }
    }

    private void drawStatButtons(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY,
                                 boolean coins, boolean enabled) {
        String[] labels = coins
                ? new String[]{"-100", "-10", "-1", "+1", "+10", "+100"}
                : new String[]{"-100%", "-10%", "-1%", "+1%", "+10%", "+100%"};
        int gap = 2;
        boolean twoRows = infoStatsTwoRows(w);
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
            drawFittedCentered(g, Component.literal(labels[i]), bx, by, btnW, btnH,
                    enabled ? TEXT : MUTED, mouseX, mouseY);
        }
    }

    private boolean clickInfoPage(double mouseX, double mouseY) {
        int leftW = infoLeftW();
        int playerTop = infoPlayerListTop();
        int playerH = infoPlayerListHeight();
        int y = playerTop - infoPlayerScroll;
        for (int i = 0; i < visiblePlayerRows.size(); i++) {
            PlayerRow row = visiblePlayerRows.get(i);
            int rowY = y + i * ROW_H;
            if (mouseX >= contentX && mouseX < contentX + leftW
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4
                    && mouseY >= playerTop && mouseY < playerTop + playerH) {
                selectedPlayerName = row.name;
                infoActionScroll = 0;
                lastInfoRefreshGameTime = -1L;
                requestInfoRefresh();
                playClick();
                return true;
            }
        }

        if (selectedPlayerName == null) {
            return false;
        }
        boolean synced = AdminPanelInfoClient.matches(selectedPlayerName);
        boolean moodOk = synced && AdminPanelInfoClient.moodEditable();
        int rightX = infoRightX();
        int rightW = infoRightW();
        if (clickStatButtons(mouseX, mouseY, rightX, infoCoinsBtnY(rightW), rightW, true, true)) {
            return true;
        }
        return clickStatButtons(mouseX, mouseY, rightX, infoSanityBtnY(rightW), rightW, false, moodOk);
    }

    private boolean clickStatButtons(double mouseX, double mouseY, int x, int y, int w,
                                     boolean coins, boolean enabled) {
        if (!enabled || selectedPlayerName == null) {
            return false;
        }
        float[] deltas = coins
                ? new float[]{-100f, -10f, -1f, 1f, 10f, 100f}
                : new float[]{-1f, -0.10f, -0.01f, 0.01f, 0.10f, 1f};
        int gap = 2;
        boolean twoRows = infoStatsTwoRows(w);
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
                playClick();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isAuditPanelExpanded()
                && mouseX >= auditX && mouseX < auditX + auditW
                && mouseY >= contentY && mouseY < contentY + contentH
                && auditMaxScroll > 0) {
            auditScroll = Mth.clamp(
                    auditScroll - (int) (scrollY * AUDIT_LINE_H), 0, auditMaxScroll);
            return true;
        }
        if (selectedCatIdx == Category.PLAYERS.ordinal()) {
            int listTop = authListTop();
            int listH = authListHeight();
            if (maxScroll > 0
                    && mouseX >= contentX && mouseX < contentX + contentW
                    && mouseY >= listTop && mouseY < listTop + listH) {
                scrollOffset = Mth.clamp(scrollOffset - (int) (scrollY * ROW_H), 0, maxScroll);
                return true;
            }
        } else if (isInfoTab()) {
            int leftW = infoLeftW();
            int playerTop = infoPlayerListTop();
            int playerH = infoPlayerListHeight();
            if (mouseX >= contentX && mouseX < contentX + leftW
                    && mouseY >= playerTop && mouseY < playerTop + playerH && infoPlayerMaxScroll > 0) {
                infoPlayerScroll = Mth.clamp(
                        infoPlayerScroll - (int) (scrollY * ROW_H), 0, infoPlayerMaxScroll);
                return true;
            }
            int midX = infoMidX();
            int midW = infoMidW();
            int listTop = infoActionTop() + 12;
            int listH = Math.max(1, infoActionH() - 12);
            if (mouseX >= midX && mouseX < midX + midW
                    && mouseY >= listTop && mouseY < listTop + listH && infoActionMaxScroll > 0) {
                infoActionScroll = Mth.clamp(
                        infoActionScroll - (int) (scrollY * INFO_ACTION_ROW), 0, infoActionMaxScroll);
                return true;
            }
        } else if (isRolePickerTab()) {
            int leftW = (int) (contentW * 0.42F);
            int rightX = contentX + leftW + GAP;
            int rightW = contentW - leftW - GAP;
            int listH = contentH - APPLY_H - 6;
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
            int leftW = (int) (contentW * 0.48F);
            int rightX = contentX + leftW + GAP;
            int rightW = contentW - leftW - GAP;
            int listTop = darkRoomListTop();
            int listH = darkRoomListHeight();
            if (mouseX >= contentX && mouseX < contentX + leftW
                    && mouseY >= listTop && mouseY < listTop + listH && darkLeftMaxScroll > 0) {
                darkLeftScroll = Mth.clamp(
                        darkLeftScroll - (int) (scrollY * ROW_H), 0, darkLeftMaxScroll);
                return true;
            }
            if (mouseX >= rightX && mouseX < rightX + rightW
                    && mouseY >= listTop && mouseY < listTop + listH && darkRightMaxScroll > 0) {
                darkRightScroll = Mth.clamp(
                        darkRightScroll - (int) (scrollY * ROW_H), 0, darkRightMaxScroll);
                return true;
            }
        } else if (isTrainingDummyTab()) {
            refreshDummyScroll();
            int leftW = dummyLeftW();
            int listTop = dummyListTop();
            int listH = dummyListHeight();
            if (dummyMaxScroll > 0
                    && mouseX >= contentX && mouseX < contentX + leftW
                    && mouseY >= listTop && mouseY < listTop + listH) {
                dummyScroll = Mth.clamp(dummyScroll - (int) (scrollY * ROW_H), 0, dummyMaxScroll);
                return true;
            }
            if (selectedDummyId != null && hitDummyInvRow(mouseX, mouseY) && scrollY != 0) {
                cycleDummyHotbar(-(int) Math.signum(scrollY));
                return true;
            }
            if (selectedDummyId != null && dummyShopMaxScroll > 0) {
                int shopTop = dummyShopListTop();
                int shopH = dummyShopListHeight();
                if (mouseX >= dummyRightX() && mouseX < dummyRightX() + dummyRightW()
                        && mouseY >= shopTop && mouseY < shopTop + shopH) {
                    dummyShopScroll = Mth.clamp(
                            dummyShopScroll - (int) (scrollY * ROLE_ROW_H), 0, dummyShopMaxScroll);
                    return true;
                }
            }
            if (selectedDummyId != null && dummyAvatarMaxScroll > 0) {
                int avatarTop = dummyAvatarListTop();
                int avatarH = dummyAvatarListHeight();
                if (mouseX >= dummyRightX() && mouseX < dummyRightX() + dummyRightW()
                        && mouseY >= avatarTop && mouseY < avatarTop + avatarH) {
                    dummyAvatarScroll = Mth.clamp(
                            dummyAvatarScroll - (int) (scrollY * dummyAvatarRowH()), 0, dummyAvatarMaxScroll);
                    return true;
                }
            }
            if (selectedDummyId != null && dummyRoleMaxScroll > 0) {
                int roleTop = dummyRoleListTop();
                int roleH = dummyRoleListHeight();
                if (mouseX >= dummyRoleColX() && mouseX < dummyRoleColX() + dummyRoleColW()
                        && mouseY >= roleTop && mouseY < roleTop + roleH) {
                    dummyRoleScroll = Mth.clamp(
                            dummyRoleScroll - (int) (scrollY * ROLE_ROW_H), 0, dummyRoleMaxScroll);
                    return true;
                }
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
        // 布局可能因权限栏显示而变化；仅所有者会收到包
        if (showAuditColumn()) {
            computeLayout();
        }
    }

    public void onDarkRoomSynced() {
        refreshDarkRoomLists();
    }

    public void onDummySynced() {
        if (selectedDummyId != null && !AdminPanelDummyClient.contains(selectedDummyId)) {
            selectedDummyId = null;
            dummyInvPage = 0;
            dummySpawnFormOpen = true;
            dummyLeftRepeating = false;
            dummyRightRepeating = false;
            layoutDummyNameBox();
            AdminPanelDummyClient.clearInfo();
        }
        refreshDummyScroll();
    }

    private boolean clickDummyClickControls(double mouseX, double mouseY) {
        int x = dummyRightX();
        int w = dummyRightW();
        int intervalY = dummyClickIntervalY();
        int btnW = dummyClickIntervalBtnW();
        int modeW = dummyClickModeW();
        int minusX = x;
        int valueX = minusX + btnW + 2;
        int valueW = Math.max(28, w - btnW * 2 - modeW - 8);
        int plusX = valueX + valueW + 2;
        int modeX = plusX + btnW + 4;
        if (hitActionButton(mouseX, mouseY, minusX, intervalY, btnW)) {
            dummyClickIntervalSec = Math.max(1, dummyClickIntervalSec - 1);
            playClick();
            return true;
        }
        if (hitActionButton(mouseX, mouseY, plusX, intervalY, btnW)) {
            dummyClickIntervalSec = Math.min(60, dummyClickIntervalSec + 1);
            playClick();
            return true;
        }
        if (hitActionButton(mouseX, mouseY, modeX, intervalY, modeW)) {
            dummyClickRepeatMode = !dummyClickRepeatMode;
            playClick();
            return true;
        }
        int clickY = dummyClickY();
        int half = dummySkillHalfW();
        if (hitActionButton(mouseX, mouseY, x, clickY, half)) {
            sendDummyClick(false);
            playClick();
            return true;
        }
        if (hitActionButton(mouseX, mouseY, dummySkillShiftX(), clickY, half)) {
            sendDummyClick(true);
            playClick();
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

    private static final int[] TIME_DELTAS = {1, 5, 10, 100};

    private boolean isMatchRunning() {
        return minecraft != null && GameUtils.isGameRunning(minecraft.level);
    }

    private void renderInGameControlPage(GuiGraphics g, int mouseX, int mouseY) {
        if (!isMatchRunning()) {
            drawFittedCentered(g,
                    Component.translatable("screen.qihai.admin_panel.in_game.not_in_game"),
                    contentX, contentY + contentH / 2 - 6, contentW, 12, MUTED, mouseX, mouseY);
            return;
        }
        int cx = contentX + contentW / 2;
        g.drawCenteredString(font,
                Component.translatable("screen.qihai.admin_panel.in_game.time")
                        .withStyle(ChatFormatting.BOLD),
                cx, contentY + 8, TEXT);
        boolean paused = isMatchTimePaused();
        Component clock = formatRemainingGameTime();
        if (paused) {
            clock = clock.copy().append(Component.translatable("screen.qihai.admin_panel.in_game.time.paused")
                    .withStyle(ChatFormatting.RED));
        }
        g.drawCenteredString(font, clock, cx, contentY + 24, GOLD);

        int rowW = Math.min(360, contentW - 16);
        int rowX = contentX + (contentW - rowW) / 2;
        int plusY = contentY + 52;
        int minusY = plusY + INFO_BTN_H + 8;
        drawTimeDeltaRow(g, rowX, plusY, rowW, mouseX, mouseY, true);
        drawTimeDeltaRow(g, rowX, minusY, rowW, mouseX, mouseY, false);
        drawFreezeButton(g, rowX, minusY + INFO_BTN_H + 12, rowW, mouseX, mouseY, paused);
    }

    private boolean isMatchTimePaused() {
        if (minecraft == null || minecraft.level == null) {
            return false;
        }
        SREGameTimeComponent time = SREGameTimeComponent.KEY.get(minecraft.level);
        return time != null && time.timeFrozen;
    }

    private Component formatRemainingGameTime() {
        if (minecraft == null || minecraft.level == null) {
            return Component.literal("--:--");
        }
        SREGameTimeComponent time = SREGameTimeComponent.KEY.get(minecraft.level);
        int ticks = time == null ? 0 : Math.max(0, time.getTime());
        int totalSec = ticks / 20;
        int min = totalSec / 60;
        int sec = totalSec % 60;
        return Component.literal(String.format("%d:%02d", min, sec));
    }

    private void drawTimeDeltaRow(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY, boolean add) {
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

    private boolean clickInGameControlPage(double mouseX, double mouseY) {
        if (!isMatchRunning()) {
            return false;
        }
        int rowW = Math.min(360, contentW - 16);
        int rowX = contentX + (contentW - rowW) / 2;
        int plusY = contentY + 52;
        int minusY = plusY + INFO_BTN_H + 8;
        if (clickTimeDeltaRow(mouseX, mouseY, rowX, plusY, rowW, true)) {
            return true;
        }
        if (clickTimeDeltaRow(mouseX, mouseY, rowX, minusY, rowW, false)) {
            return true;
        }
        return clickFreezeButton(mouseX, mouseY, rowX, minusY + INFO_BTN_H + 12, rowW);
    }

    private void drawFreezeButton(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY, boolean paused) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + APPLY_H;
        int bg = hover ? 0xAA5A4020 : 0x88503018;
        g.fill(x, y, x + w, y + APPLY_H, bg);
        g.renderOutline(x, y, w, APPLY_H, hover ? GOLD : BORDER);
        Component label = Component.translatable(paused
                ? "screen.qihai.admin_panel.in_game.time.resume"
                : "screen.qihai.admin_panel.in_game.time.pause");
        g.drawCenteredString(font, label, x + w / 2, y + 7, TEXT);
    }

    private boolean clickFreezeButton(double mouseX, double mouseY, int x, int y, int w) {
        if (mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + APPLY_H) {
            ClientPlayNetworking.send(new AdminPanelFreezeTimeC2SPayload(!isMatchTimePaused()));
            playClick();
            return true;
        }
        return false;
    }

    private boolean clickTimeDeltaRow(double mouseX, double mouseY, int x, int y, int w, boolean add) {
        int gap = 6;
        int btnW = (w - gap * 3) / 4;
        for (int i = 0; i < TIME_DELTAS.length; i++) {
            int bx = x + i * (btnW + gap);
            if (mouseX >= bx && mouseX < bx + btnW && mouseY >= y && mouseY < y + INFO_BTN_H) {
                int delta = add ? TIME_DELTAS[i] : -TIME_DELTAS[i];
                ClientPlayNetworking.send(new AdminPanelAdjustTimeC2SPayload(delta));
                playClick();
                return true;
            }
        }
        return false;
    }

    private void renderDarkRoomPage(GuiGraphics g, int mouseX, int mouseY) {
        int leftW = (int) (contentW * 0.48F);
        int rightX = contentX + leftW + GAP;
        int rightW = contentW - leftW - GAP;
        int titleY = darkRoomTitleY();
        int listTop = darkRoomListTop();
        int listH = darkRoomListHeight();

        g.drawString(font, Component.translatable("screen.qihai.admin_panel.dark_room.players")
                        .withStyle(ChatFormatting.BOLD),
                contentX, titleY, TEXT, false);
        g.drawString(font, Component.translatable("screen.qihai.admin_panel.dark_room.room")
                        .withStyle(ChatFormatting.BOLD),
                rightX, titleY, TEXT, false);

        renderDarkRoomColumn(g, mouseX, mouseY, contentX, leftW, listTop, listH,
                darkLeftRows, darkLeftScroll, false);
        renderScrollbar(g, contentX + leftW - SCROLL_W - 1, listTop, listH,
                darkLeftScroll, darkLeftMaxScroll);

        g.fill(contentX + leftW + 2, listTop, contentX + leftW + 4, listTop + listH, 0x338B6914);

        renderDarkRoomColumn(g, mouseX, mouseY, rightX, rightW, listTop, listH,
                darkRightRows, darkRightScroll, true);
        renderScrollbar(g, rightX + rightW - SCROLL_W - 1, listTop, listH,
                darkRightScroll, darkRightMaxScroll);
    }

    private void renderDarkRoomColumn(GuiGraphics g, int mouseX, int mouseY,
                                      int x, int w, int listTop, int listH,
                                      List<PlayerRow> list, int scroll, boolean inRoom) {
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
            PlayerFaceRenderer.draw(g, row.skin, faceX, faceY, FACE);
            int nameX = faceX + FACE + 8;
            int nameMaxW = Math.max(12, x + w - SCROLL_W - 4 - nameX);
            drawFittedLeft(g, Component.literal(row.name), nameX, rowY + 12, nameMaxW, TEXT, false,
                    mouseX, mouseY, 10);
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

    private boolean clickDarkRoomPage(double mouseX, double mouseY) {
        int leftW = (int) (contentW * 0.48F);
        int rightX = contentX + leftW + GAP;
        int rightW = contentW - leftW - GAP;
        int listTop = darkRoomListTop();
        int listH = darkRoomListHeight();

        if (clickDarkRoomColumn(mouseX, mouseY, contentX, leftW, listTop, listH,
                darkLeftRows, darkLeftScroll, true)) {
            return true;
        }
        return clickDarkRoomColumn(mouseX, mouseY, rightX, rightW, listTop, listH,
                darkRightRows, darkRightScroll, false);
    }

    private boolean clickDarkRoomColumn(double mouseX, double mouseY,
                                        int x, int w, int listTop, int listH,
                                        List<PlayerRow> list, int scroll, boolean add) {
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
            // 点击头像（或整行）加入/移出
            boolean hitFace = mouseX >= faceX && mouseX < faceX + FACE
                    && mouseY >= faceY && mouseY < faceY + FACE;
            boolean hitRow = mouseX >= x && mouseX < x + w - SCROLL_W - 2
                    && mouseY >= rowY && mouseY < rowY + ROW_H - 4;
            if (hitFace || hitRow) {
                ClientPlayNetworking.send(new AdminPanelDarkRoomToggleC2SPayload(row.name, add));
                playClick();
                return true;
            }
        }
        return false;
    }

    private void renderAuditColumn(GuiGraphics g, int mouseX, int mouseY) {
        int x = auditX;
        int w = auditW;
        if (w <= 0) {
            return;
        }
        g.fill(x - 4, contentY - 2, x, contentY + contentH + 2, 0x338B6914);
        drawFittedLeft(g, Component.translatable("screen.qihai.admin_panel.audit.title")
                        .withStyle(ChatFormatting.BOLD),
                x, contentY, Math.max(20, w), GOLD, false, mouseX, mouseY, 10);
        int listTop = contentY + 14;
        int listH = Math.max(1, contentH - 14);
        int textMaxW = Math.max(16, w - SCROLL_W - 5);
        List<AdminPanelAuditLog.Entry> entries = AdminPanelAuditClient.entries();
        // 新日志在底部，从末尾往上展示时滚动偏移按行
        auditMaxScroll = Math.max(0, entries.size() * AUDIT_LINE_H - listH);
        auditScroll = Mth.clamp(auditScroll, 0, auditMaxScroll);
        g.fill(x, listTop, x + w, listTop + listH, 0x22000000);
        g.enableScissor(x, listTop, x + w, listTop + listH);
        if (entries.isEmpty()) {
            drawFittedLeft(g, Component.translatable("screen.qihai.admin_panel.audit.empty"),
                    x + 4, listTop + 4, textMaxW, MUTED, false, mouseX, mouseY, 10);
        } else {
            // 最新在底部：从最后一条向前画，配合 scroll
            int startIndex = Math.max(0, entries.size() - 1
                    - (auditScroll + listH) / AUDIT_LINE_H - 2);
            for (int i = startIndex; i < entries.size(); i++) {
                int lineY = listTop + (i * AUDIT_LINE_H) - auditScroll;
                if (lineY + AUDIT_LINE_H < listTop || lineY > listTop + listH) {
                    continue;
                }
                AdminPanelAuditLog.Entry e = entries.get(i);
                String time = LocalDateTime.ofInstant(Instant.ofEpochMilli(e.timeMs()), ZoneId.systemDefault())
                        .format(AUDIT_TIME);
                String headerFull = time + " " + e.actor();
                Component headerShown = ellipsize(Component.literal(headerFull), textMaxW);
                g.drawString(font, headerShown, x + 3, lineY + 1, MUTED, false);
                Object[] args = e.args().toArray();
                Component action = Component.translatable(e.actionKey(), args);
                String actionFull = action.getString();
                Component actionShown = ellipsize(action, textMaxW);
                g.drawString(font, actionShown, x + 3, lineY + 11, TEXT, false);
                boolean rowHover = mouseX >= x && mouseX < x + w - SCROLL_W
                        && mouseY >= Math.max(listTop, lineY)
                        && mouseY < Math.min(listTop + listH, lineY + AUDIT_LINE_H);
                if (rowHover && (!headerShown.getString().equals(headerFull)
                        || !actionShown.getString().equals(actionFull))) {
                    hoveredTooltip = Component.literal(headerFull + " - " + actionFull);
                }
            }
        }
        g.disableScissor();
        renderScrollbar(g, x + w - SCROLL_W, listTop, listH, auditScroll, auditMaxScroll);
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
        // 局外预定：已被他人预定的身份不可再预定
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

    private void drawActionButton(GuiGraphics g, int mouseX, int mouseY, int x, int y, int w,
                                  boolean enabled, String labelKey, int hoverBg, int idleBg, int accent) {
        boolean hover = enabled && hitActionButton(mouseX, mouseY, x, y, w);
        int bg = !enabled ? 0x66443322 : (hover ? hoverBg : idleBg);
        g.fill(x, y, x + w, y + APPLY_H, bg);
        g.renderOutline(x, y, w, APPLY_H, enabled ? (hover ? GOLD : accent) : MUTED);
        drawFittedCentered(g, Component.translatable(labelKey),
                x, y, w, APPLY_H, enabled ? TEXT : MUTED, mouseX, mouseY);
    }

    private static boolean hitActionButton(double mouseX, double mouseY, int x, int y, int w) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + APPLY_H;
    }

    private void drawFittedCentered(GuiGraphics g, Component text, int boxX, int boxY, int boxW, int boxH,
                                    int color, int mouseX, int mouseY) {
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
        Component shown = tw > maxUnscaled ? ellipsize(text, maxUnscaled) : text;
        int shownW = font.width(shown);
        g.pose().pushPose();
        g.pose().translate(boxX + boxW / 2.0F, boxY + boxH / 2.0F, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, shown, -shownW / 2, -font.lineHeight / 2, color, true);
        g.pose().popPose();
        if (hover && (tw > maxUnscaled || scale < 0.85F)) {
            hoveredTooltip = text;
        }
    }

    private void drawFittedLeft(GuiGraphics g, Component text, int x, int y, int maxW,
                                int color, boolean shadow, int mouseX, int mouseY, int hoverH) {
        int avail = Math.max(4, maxW);
        int tw = font.width(text);
        if (tw <= avail) {
            g.drawString(font, text, x, y, color, shadow);
            return;
        }
        Component shown = ellipsize(text, avail);
        g.drawString(font, shown, x, y, color, shadow);
        if (mouseX >= x && mouseX < x + avail && mouseY >= y - 1 && mouseY < y + hoverH) {
            hoveredTooltip = text;
        }
    }

    private Component ellipsize(Component text, int maxW) {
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

    private static int blendColors(int c1, int c2, float t) {
        int a1 = c1 >>> 24, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = c2 >>> 24, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        return ((int) (a1 + (a2 - a1) * t) << 24)
                | ((int) (r1 + (r2 - r1) * t) << 16)
                | ((int) (g1 + (g2 - g1) * t) << 8)
                | (int) (b1 + (b2 - b1) * t);
    }
}
