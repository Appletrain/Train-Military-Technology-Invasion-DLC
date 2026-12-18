package io.qihai.role.lasthope;

import io.wifi.starrailexpress.cca.SREPlayerPsychoComponent;
import io.wifi.starrailexpress.contract.economy.EconomyEvents.LedgerCategory;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 希望时刻内商店购买记录：时刻结束时清除购入物品、返还金币与冷却，并关闭疯狂模式。
 * <p>
 * 已由 {@link LastHopeCheckpoint} 回溯的玩家：库存/金币/CD 已恢复，此处仅补关疯狂模式。
 * 未回溯者（含「最后的希望」本人）：完整回退购买。
 */
public final class LastHopeShopPurchaseTracker {

    private static final Map<UUID, List<Purchase>> PURCHASES = new ConcurrentHashMap<>();

    private LastHopeShopPurchaseTracker() {
    }

    public static void clear() {
        PURCHASES.clear();
    }

    /** 希望时刻内成功购买后记录（由 Habitrain RoleShopHooks.onAnyBuy 调用）。 */
    public static void record(@Nullable ServerPlayer buyer, @Nullable ShopEntry entry, int price) {
        if (buyer == null || entry == null || !LastHopeRedemptionHandler.isActive()) {
            return;
        }
        ItemStack stack = entry.stack();
        if (stack == null || stack.isEmpty()) {
            return;
        }
        Item item = stack.getItem();
        boolean psycho = stack.is(TMMItems.PSYCHO_MODE);
        Purchase purchase = new Purchase(
                item,
                Math.max(1, stack.getCount()),
                Math.max(0, price),
                psycho,
                stack.is(TMMItems.GRENADE));
        PURCHASES.computeIfAbsent(buyer.getUUID(), id -> Collections.synchronizedList(new ArrayList<>()))
                .add(purchase);
    }

    /**
     * 希望时刻结束：回退购买。
     *
     * @param checkpointRestored 已由检查点回溯的玩家 UUID；为空表示无人回溯（需完整回退）
     */
    public static void revertAfterHopeMoment(@Nullable MinecraftServer server,
            @Nullable Set<UUID> checkpointRestored) {
        if (server == null || PURCHASES.isEmpty()) {
            PURCHASES.clear();
            return;
        }
        Map<UUID, List<Purchase>> snapshot = Map.copyOf(PURCHASES);
        PURCHASES.clear();
        Set<UUID> restored = checkpointRestored == null ? Set.of() : checkpointRestored;

        for (Map.Entry<UUID, List<Purchase>> entry : snapshot.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || entry.getValue() == null || entry.getValue().isEmpty()) {
                continue;
            }
            if (restored.contains(entry.getKey())) {
                // 检查点已恢复库存/金币/CD；补关疯狂模式即可
                stopPsycho(player);
                continue;
            }
            fullRevert(player, entry.getValue());
        }
    }

    private static void fullRevert(ServerPlayer player, List<Purchase> purchases) {
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);
        int refund = 0;
        boolean boughtGrenade = false;
        boolean anyPsycho = false;

        for (Purchase purchase : purchases) {
            if (purchase.psycho) {
                anyPsycho = true;
                player.getCooldowns().removeCooldown(TMMItems.PSYCHO_MODE);
            } else {
                removeItems(player, purchase.item, purchase.count);
                player.getCooldowns().removeCooldown(purchase.item);
            }
            refund += purchase.price;
            if (purchase.grenade) {
                boughtGrenade = true;
            }
        }

        if (anyPsycho) {
            stopPsycho(player);
        }
        if (shop != null) {
            if (refund > 0) {
                shop.mutateBalance(refund, LedgerCategory.ADMIN_OR_REFUND, QihaiRoles.LAST_HOPE_ID, null);
            }
            if (boughtGrenade) {
                shop.grenadeLastPurchaseTime = 0L;
                shop.sync();
            }
        }

        player.displayClientMessage(
                Component.translatable("message.qihai.last_hope.shop_reverted")
                        .withStyle(ChatFormatting.YELLOW),
                true);
        player.sendSystemMessage(
                Component.translatable("message.qihai.last_hope.shop_reverted")
                        .withStyle(ChatFormatting.YELLOW));
    }

    private static void stopPsycho(ServerPlayer player) {
        SREPlayerPsychoComponent psycho = SREPlayerPsychoComponent.KEY.get(player);
        if (psycho.getPsychoTicks() > 0) {
            psycho.stopPsychoAndSync();
        }
        player.getCooldowns().removeCooldown(TMMItems.PSYCHO_MODE);
    }

    private static void removeItems(ServerPlayer player, Item item, int count) {
        int remaining = count;
        for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.is(item)) {
                continue;
            }
            int take = Math.min(remaining, stack.getCount());
            stack.shrink(take);
            remaining -= take;
        }
        // 副手
        ItemStack off = player.getOffhandItem();
        if (remaining > 0 && off.is(item)) {
            int take = Math.min(remaining, off.getCount());
            off.shrink(take);
        }
    }

    private record Purchase(Item item, int count, int price, boolean psycho, boolean grenade) {
    }
}
