package io.qihai.client.admin;

import io.qihai.network.AdminPanelDummyInfoSyncS2CPayload;
import io.qihai.network.AdminPanelDummySyncS2CPayload;
import io.qihai.network.AdminPanelInfoSyncS2CPayload;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** 客户端缓存的训练人偶名单与选中人偶物品栏。 */
public final class AdminPanelDummyClient {

    private static final List<AdminPanelDummySyncS2CPayload.Entry> ENTRIES = new ArrayList<>();
    private static UUID infoId;
    private static String infoName = "";
    private static int selectedSlot;
    /** 本地刚切换的快捷栏；用于忽略过期 info 同步把选中格盖回去。 */
    private static int pendingSelected = -1;
    private static int pendingSelectedTicks;
    private static String roleId = "";
    private static boolean participating;
    private static boolean locked = true;
    private static int coins;
    private static final List<AdminPanelDummyInfoSyncS2CPayload.ShopItem> shop = new ArrayList<>();
    private static final List<AdminPanelInfoSyncS2CPayload.InvSlot> inventory = new ArrayList<>();

    private AdminPanelDummyClient() {
    }

    public static void clear() {
        ENTRIES.clear();
        clearInfo();
    }

    public static void clearInfo() {
        infoId = null;
        infoName = "";
        selectedSlot = 0;
        pendingSelected = -1;
        pendingSelectedTicks = 0;
        roleId = "";
        participating = false;
        locked = true;
        coins = 0;
        shop.clear();
        inventory.clear();
    }

    public static void applySync(List<AdminPanelDummySyncS2CPayload.Entry> entries) {
        ENTRIES.clear();
        if (entries == null) {
            return;
        }
        for (AdminPanelDummySyncS2CPayload.Entry entry : entries) {
            if (entry != null && entry.id() != null && entry.name() != null && !entry.name().isBlank()) {
                ENTRIES.add(entry);
            }
        }
    }

    public static void applyInfo(AdminPanelDummyInfoSyncS2CPayload payload) {
        if (payload == null || payload.dummyId() == null
                || payload.dummyId().getMostSignificantBits() == 0L
                && payload.dummyId().getLeastSignificantBits() == 0L) {
            clearInfo();
            return;
        }
        infoId = payload.dummyId();
        infoName = payload.name() == null ? "" : payload.name();
        int syncedSelected = Math.max(0, payload.selected());
        if (pendingSelected >= 0 && pendingSelectedTicks > 0 && syncedSelected != pendingSelected) {
            selectedSlot = pendingSelected;
            pendingSelectedTicks--;
        } else {
            selectedSlot = syncedSelected;
            pendingSelected = -1;
            pendingSelectedTicks = 0;
        }
        roleId = payload.roleId() == null ? "" : payload.roleId();
        participating = payload.participating();
        locked = payload.locked();
        coins = Math.max(0, payload.coins());
        shop.clear();
        if (payload.shop() != null) {
            shop.addAll(payload.shop());
        }
        inventory.clear();
        if (payload.inventory() != null) {
            inventory.addAll(payload.inventory());
        }
    }

    public static List<AdminPanelDummySyncS2CPayload.Entry> entries() {
        return Collections.unmodifiableList(ENTRIES);
    }

    public static int count() {
        return ENTRIES.size();
    }

    public static boolean contains(UUID id) {
        return find(id) != null;
    }

    public static AdminPanelDummySyncS2CPayload.Entry find(UUID id) {
        if (id == null) {
            return null;
        }
        for (AdminPanelDummySyncS2CPayload.Entry entry : ENTRIES) {
            if (id.equals(entry.id())) {
                return entry;
            }
        }
        return null;
    }

    public static boolean matchesInfo(UUID id) {
        return id != null && id.equals(infoId);
    }

    public static String infoName() {
        return infoName;
    }

    public static List<AdminPanelInfoSyncS2CPayload.InvSlot> inventory() {
        return Collections.unmodifiableList(inventory);
    }

    public static int selectedSlot() {
        return selectedSlot;
    }

    public static void setSelectedSlot(int slot) {
        selectedSlot = Math.max(0, slot);
        pendingSelected = selectedSlot;
        pendingSelectedTicks = 20;
    }

    public static String roleId() {
        return roleId;
    }

    public static boolean participating() {
        return participating;
    }

    public static boolean locked() {
        return locked;
    }

    public static int coins() {
        return coins;
    }

    public static List<AdminPanelDummyInfoSyncS2CPayload.ShopItem> shop() {
        return Collections.unmodifiableList(shop);
    }
}
