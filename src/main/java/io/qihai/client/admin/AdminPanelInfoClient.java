package io.qihai.client.admin;

import io.qihai.network.AdminPanelInfoSyncS2CPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 管理面板「玩家信息」客户端缓存。
 */
public final class AdminPanelInfoClient {

    private static String playerName = "";
    private static int coins;
    private static float sanity = 1f;
    private static boolean moodEditable;
    private static final List<AdminPanelInfoSyncS2CPayload.InvSlot> inventory = new ArrayList<>();
    private static final List<String> actions = new ArrayList<>();
    private static long syncGameTime = -1L;

    private AdminPanelInfoClient() {
    }

    public static void clear() {
        playerName = "";
        coins = 0;
        sanity = 1f;
        moodEditable = false;
        inventory.clear();
        actions.clear();
        syncGameTime = -1L;
    }

    public static void applySync(AdminPanelInfoSyncS2CPayload payload) {
        if (payload == null) {
            clear();
            return;
        }
        playerName = payload.playerName() == null ? "" : payload.playerName();
        coins = payload.coins();
        sanity = payload.sanity();
        moodEditable = payload.moodEditable();
        inventory.clear();
        if (payload.inventory() != null) {
            inventory.addAll(payload.inventory());
        }
        actions.clear();
        if (payload.actions() != null) {
            actions.addAll(payload.actions());
        }
    }

    public static void markSynced(long gameTime) {
        syncGameTime = gameTime;
    }

    public static long syncGameTime() {
        return syncGameTime;
    }

    public static String playerName() {
        return playerName;
    }

    public static int coins() {
        return coins;
    }

    public static float sanity() {
        return sanity;
    }

    public static boolean moodEditable() {
        return moodEditable;
    }

    public static List<AdminPanelInfoSyncS2CPayload.InvSlot> inventory() {
        return Collections.unmodifiableList(inventory);
    }

    public static List<String> actions() {
        return Collections.unmodifiableList(actions);
    }

    public static boolean matches(String name) {
        return name != null && name.equals(playerName);
    }

    /** 将缓存槽位转为 ItemStack，供渲染图标。 */
    public static ItemStack toStack(AdminPanelInfoSyncS2CPayload.InvSlot slot) {
        if (slot == null || slot.itemId() == null || slot.itemId().isBlank() || slot.count() <= 0) {
            return ItemStack.EMPTY;
        }
        ResourceLocation id = ResourceLocation.tryParse(slot.itemId());
        if (id == null) {
            return ItemStack.EMPTY;
        }
        var item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item, Math.min(slot.count(), 99));
    }
}
