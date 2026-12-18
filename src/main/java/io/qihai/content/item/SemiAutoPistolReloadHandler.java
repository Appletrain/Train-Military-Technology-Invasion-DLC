package io.qihai.content.item;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.content.combat.WeaponUseRestrictions;
import io.wifi.starrailexpress.index.TMMSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 半自动手枪换弹。
 * <ul>
 *   <li>普通半自动手枪、QH2：持续 {@link #RELOAD_TICKS}（5 秒）直接装满；主手离开该枪则中断。</li>
 *   <li>QH3：不直接换弹。按 R 切换背包手枪弹夹，耗时 {@link #MAGAZINE_SWAP_TICKS}（2 秒）；优先弹药更多的弹夹。</li>
 * </ul>
 */
public final class SemiAutoPistolReloadHandler {

    /** 5 秒 = 100 tick（QH3 不适用） */
    public static final int RELOAD_TICKS = 100;
    /** QH3 手枪弹夹更换：2 秒 = 40 tick */
    public static final int MAGAZINE_SWAP_TICKS = 40;

    private static final Map<UUID, Integer> RELOAD_REMAINING = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SWAP_REMAINING = new ConcurrentHashMap<>();

    private SemiAutoPistolReloadHandler() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!RELOAD_REMAINING.isEmpty()) {
                Iterator<Map.Entry<UUID, Integer>> it = RELOAD_REMAINING.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<UUID, Integer> entry = it.next();
                    ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                    if (player == null) {
                        it.remove();
                        continue;
                    }
                    if (!canReload(player) || !isTimedReloadPistol(player.getMainHandItem())) {
                        it.remove();
                        if (player.isAlive() && !player.isSpectator()) {
                            player.displayClientMessage(
                                    Component.translatable("item.qihai.semi_auto_pistol.reload_cancel")
                                            .withStyle(ChatFormatting.RED),
                                    true);
                        }
                        continue;
                    }

                    int left = entry.getValue() - 1;
                    if (left <= 0) {
                        it.remove();
                        completeReload(player);
                    } else {
                        entry.setValue(left);
                        if (left % 20 == 0) {
                            player.displayClientMessage(
                                    Component.translatable("item.qihai.semi_auto_pistol.reload_progress",
                                            (left + 19) / 20).withStyle(ChatFormatting.AQUA),
                                    true);
                        }
                    }
                }
            }
            if (!SWAP_REMAINING.isEmpty()) {
                Iterator<Map.Entry<UUID, Integer>> it = SWAP_REMAINING.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<UUID, Integer> entry = it.next();
                    ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                    if (player == null) {
                        it.remove();
                        continue;
                    }
                    ItemStack main = player.getMainHandItem();
                    if (!canReload(player) || !SemiAutoPistolItem.isQh3(main)) {
                        it.remove();
                        if (player.isAlive() && !player.isSpectator()) {
                            player.displayClientMessage(
                                    Component.translatable("item.qihai.semi_auto_pistol_mk3.magazine_swap_cancel")
                                            .withStyle(ChatFormatting.RED),
                                    true);
                        }
                        continue;
                    }

                    int left = entry.getValue() - 1;
                    if (left <= 0) {
                        it.remove();
                        completeMagazineSwap(player, main);
                    } else {
                        entry.setValue(left);
                        if (left % 20 == 0) {
                            player.displayClientMessage(
                                    Component.translatable("item.qihai.semi_auto_pistol_mk3.magazine_swap_progress",
                                            (left + 19) / 20).withStyle(ChatFormatting.AQUA),
                                    true);
                        }
                    }
                }
            }
        });
    }

    public static boolean isReloading(ServerPlayer player) {
        UUID id = player.getUUID();
        return RELOAD_REMAINING.containsKey(id) || SWAP_REMAINING.containsKey(id);
    }

    public static void clearPlayer(UUID playerId) {
        if (playerId != null) {
            RELOAD_REMAINING.remove(playerId);
            SWAP_REMAINING.remove(playerId);
        }
    }

    public static void clearAll() {
        RELOAD_REMAINING.clear();
        SWAP_REMAINING.clear();
    }

    /** 可走 5 秒直接换弹的枪（普通半自动手枪、QH2）。 */
    private static boolean isTimedReloadPistol(ItemStack stack) {
        return SemiAutoPistolItem.isSemiAutoPistol(stack) && !SemiAutoPistolItem.isQh3(stack);
    }

    private static boolean canReload(ServerPlayer player) {
        if (player == null || player.isRemoved() || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        if (!PlayerParticipation.isActive(player) && !player.isCreative()) {
            return false;
        }
        return !WeaponUseRestrictions.isBlocked(player);
    }

    /** @return true 若已开始换弹或换弹夹 */
    public static boolean tryStart(ServerPlayer player) {
        if (!canReload(player)) {
            return false;
        }
        ItemStack stack = player.getMainHandItem();
        if (!SemiAutoPistolItem.isSemiAutoPistol(stack)) {
            return false;
        }
        if (SemiAutoPistolItem.isQh3(stack)) {
            return tryStartMagazineSwap(player);
        }
        if (SemiAutoPistolItem.getShotsRemaining(stack) >= SemiAutoPistolItem.MAX_SHOTS) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_pistol.reload_full")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }
        if (isReloading(player)) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_pistol.reload_busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        RELOAD_REMAINING.put(player.getUUID(), RELOAD_TICKS);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 0.8f,
                1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.semi_auto_pistol.reload_start", RELOAD_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    /** QH3：开始 2 秒手枪弹夹更换。 */
    private static boolean tryStartMagazineSwap(ServerPlayer player) {
        if (SWAP_REMAINING.containsKey(player.getUUID())) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_pistol_mk3.magazine_swap_busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }
        if (findBestMagazineSlot(player) < 0) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_pistol_mk3.no_magazine")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }

        SWAP_REMAINING.put(player.getUUID(), MAGAZINE_SWAP_TICKS);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 0.8f,
                1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.semi_auto_pistol_mk3.magazine_swap_start",
                                MAGAZINE_SWAP_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    private static void completeMagazineSwap(ServerPlayer player, ItemStack pistol) {
        int bestSlot = findBestMagazineSlot(player);
        if (bestSlot < 0) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_pistol_mk3.no_magazine")
                            .withStyle(ChatFormatting.RED),
                    true);
            return;
        }

        ItemStack magazine = player.getInventory().getItem(bestSlot);
        int gunAmmo = SemiAutoPistolItem.getShotsRemaining(pistol);
        int magAmmo = PistolMagazineItem.getAmmoRemaining(magazine);

        int loadIntoGun = Math.min(magAmmo, SemiAutoPistolItem.MAX_SHOTS);
        int storeIntoMag = Math.max(0, Math.min(PistolMagazineItem.MAX_AMMO, gunAmmo));

        pistol.setDamageValue(Math.max(0, pistol.getMaxDamage() - loadIntoGun));
        magazine.setDamageValue(Math.max(0, magazine.getMaxDamage() - storeIntoMag));

        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 1f,
                1.05f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.semi_auto_pistol_mk3.magazine_swapped",
                                loadIntoGun, storeIntoMag)
                        .withStyle(ChatFormatting.GREEN),
                true);
    }

    /** 优先弹药更多的手枪弹夹。 */
    private static int findBestMagazineSlot(ServerPlayer player) {
        int bestSlot = -1;
        int bestAmmo = -1;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack inv = player.getInventory().getItem(i);
            if (!PistolMagazineItem.isPistolMagazine(inv)) {
                continue;
            }
            int ammo = PistolMagazineItem.getAmmoRemaining(inv);
            if (ammo > bestAmmo) {
                bestAmmo = ammo;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    public static void cancel(ServerPlayer player, boolean message) {
        UUID id = player.getUUID();
        boolean cancelledReload = RELOAD_REMAINING.remove(id) != null;
        boolean cancelledSwap = SWAP_REMAINING.remove(id) != null;
        if (!message || (!cancelledReload && !cancelledSwap)) {
            return;
        }
        if (cancelledSwap) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_pistol_mk3.magazine_swap_cancel")
                            .withStyle(ChatFormatting.RED),
                    true);
        } else {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_pistol.reload_cancel")
                            .withStyle(ChatFormatting.RED),
                    true);
        }
    }

    private static void completeReload(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!isTimedReloadPistol(stack)) {
            return;
        }
        stack.setDamageValue(0);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 1f,
                1.1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.semi_auto_pistol.reloaded")
                        .withStyle(ChatFormatting.GREEN),
                true);
    }
}
