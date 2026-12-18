package io.qihai.content.item;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.content.combat.WeaponUseRestrictions;
import io.qihai.role.AndersonGroupOverloadBuff;
import io.qihai.role.falcon.ArFalconAssaultRoleData;
import io.qihai.role.falcon.ArFalconDeadshotRoleData;
import io.wifi.starrailexpress.index.TMMSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 机械步枪 / 射手步枪换弹。
 * <ul>
 *   <li>普通机械步枪、射手步枪：持续 {@link #RELOAD_TICKS}（12 秒）；须主手持枪，切换物品栏则重置换弹时间。
 *       突击「猎鹰协议」或安德森「群体超载」激活时各加快 5 秒换弹。</li>
 *   <li>QH2 型机械步枪：按 R 切换背包「弹夹」（25 发），耗时 {@link #MAGAZINE_SWAP_TICKS}（2 秒）。</li>
 *   <li>射手步枪 QH2：按 R 切换背包「射手步枪弹夹」（15 发），耗时同上；优先弹药更多的弹夹。</li>
 * </ul>
 */
public final class MechanicalRifleReloadHandler {

    /** 可走 12 秒计时换弹的枪（机械步枪非 QH2、射手步枪非 QH2）。 */
    public static boolean isTimedReloadRifle(ItemStack stack) {
        if (SemiAutoRifleItem.isSemiAutoRifle(stack)) {
            return !SemiAutoRifleItem.isQh2(stack);
        }
        return MechanicalRifleItem.isMechanicalRifle(stack) && !MechanicalRifleItem.isQh2(stack);
    }

    /** 12 秒 = 240 tick */
    public static final int RELOAD_TICKS = 240;
    /** QH2 弹夹更换：2 秒 = 40 tick */
    public static final int MAGAZINE_SWAP_TICKS = 40;

    private static final Map<UUID, Integer> RELOAD_REMAINING = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> SWAP_REMAINING = new ConcurrentHashMap<>();
    /** 本次弹夹更换是否来自射手步枪 QH2。 */
    private static final Set<UUID> SEMI_SWAP = ConcurrentHashMap.newKeySet();

    private MechanicalRifleReloadHandler() {
    }

    public static int getReloadTicks(Player player) {
        int ticks = RELOAD_TICKS;
        if (ArFalconAssaultRoleData.isSkillActive(player)) {
            ticks = Math.max(1, ticks - ArFalconAssaultRoleData.RELOAD_SPEEDUP_TICKS);
        }
        if (AndersonGroupOverloadBuff.isActive(player)) {
            ticks = Math.max(1, ticks - AndersonGroupOverloadBuff.RELOAD_SPEEDUP_TICKS);
        }
        return ticks;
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
                    ItemStack main = player.getMainHandItem();
                    if (!canReload(player) || !isTimedReloadRifle(main)) {
                        it.remove();
                        if (player.isAlive() && !player.isSpectator()) {
                            player.displayClientMessage(
                                    Component.translatable(reloadCancelKey(main))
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
                                    Component.translatable(langPrefix(main) + ".reload_progress",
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
                    boolean semiSwap = SEMI_SWAP.contains(player.getUUID());
                    if (!canReload(player) || !isMagazineSwapGun(main) || semiSwap != SemiAutoRifleItem.isQh2(main)) {
                        it.remove();
                        SEMI_SWAP.remove(player.getUUID());
                        if (player.isAlive() && !player.isSpectator()) {
                            player.displayClientMessage(
                                    Component.translatable(swapPrefix(semiSwap) + ".magazine_swap_cancel")
                                            .withStyle(ChatFormatting.RED),
                                    true);
                        }
                        continue;
                    }

                    int left = entry.getValue() - 1;
                    if (left <= 0) {
                        it.remove();
                        SEMI_SWAP.remove(player.getUUID());
                        if (semiSwap) {
                            completeSemiAutoMagazineSwap(player, main);
                        } else {
                            completeMagazineSwap(player, main);
                        }
                    } else {
                        entry.setValue(left);
                        if (left % 20 == 0) {
                            player.displayClientMessage(
                                    Component.translatable(swapPrefix(semiSwap) + ".magazine_swap_progress",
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
            SEMI_SWAP.remove(playerId);
        }
    }

    public static void clearAll() {
        RELOAD_REMAINING.clear();
        SWAP_REMAINING.clear();
        SEMI_SWAP.clear();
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

    /** @return true 若已处理（计时换弹开始 / QH2 弹夹切换开始） */
    public static boolean tryStart(ServerPlayer player) {
        if (!canReload(player)) {
            return false;
        }
        ItemStack stack = player.getMainHandItem();
        if (SemiAutoRifleItem.isQh2(stack)) {
            return tryStartSemiAutoMagazineSwap(player);
        }
        if (SemiAutoRifleItem.isSemiAutoRifle(stack)) {
            if (ArFalconDeadshotRoleData.blocksReload(player)) {
                player.displayClientMessage(
                        Component.translatable("message.qihai.deadshot.no_reload")
                                .withStyle(ChatFormatting.YELLOW),
                        true);
                return false;
            }
            return tryStartTimedReload(player, stack);
        }
        if (!MechanicalRifleItem.isMechanicalRifle(stack)) {
            return false;
        }
        if (MechanicalRifleItem.isQh2(stack)) {
            return tryStartMagazineSwap(player, stack);
        }
        return tryStartTimedReload(player, stack);
    }

    private static boolean tryStartTimedReload(ServerPlayer player, ItemStack stack) {
        int remaining = shotsRemaining(stack, player);
        int effMax = effectiveMaxShots(stack, player);
        String prefix = langPrefix(stack);
        if (remaining >= effMax) {
            player.displayClientMessage(
                    Component.translatable(prefix + ".reload_full")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }
        if (isReloading(player)) {
            player.displayClientMessage(
                    Component.translatable(prefix + ".reload_busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        int reloadTicks = getReloadTicks(player);
        RELOAD_REMAINING.put(player.getUUID(), reloadTicks);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 0.8f,
                1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable(prefix + ".reload_start", reloadTicks / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    private static int shotsRemaining(ItemStack stack, Player player) {
        if (SemiAutoRifleItem.isSemiAutoRifle(stack)) {
            return SemiAutoRifleItem.getShotsRemaining(stack, player);
        }
        return MechanicalRifleItem.getShotsRemaining(stack, player);
    }

    private static int effectiveMaxShots(ItemStack stack, Player player) {
        if (SemiAutoRifleItem.isSemiAutoRifle(stack)) {
            return SemiAutoRifleItem.getEffectiveMaxShots(player);
        }
        return MechanicalRifleItem.getEffectiveMaxShots(player);
    }

    private static String langPrefix(ItemStack stack) {
        return SemiAutoRifleItem.isSemiAutoRifle(stack)
                ? "item.qihai.semi_auto_rifle"
                : "item.qihai.mechanical_rifle";
    }

    private static String reloadCancelKey(ItemStack stack) {
        return langPrefix(stack) + ".reload_cancel";
    }

    /** QH2：开始 2 秒弹夹更换引导。 */
    private static boolean tryStartMagazineSwap(ServerPlayer player, ItemStack rifle) {
        cancel(player, false);
        if (findBestMagazineSlot(player) < 0) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.mechanical_rifle_mk2.no_magazine")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        if (SWAP_REMAINING.containsKey(player.getUUID())) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.mechanical_rifle_mk2.magazine_swap_busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        SWAP_REMAINING.put(player.getUUID(), MAGAZINE_SWAP_TICKS);
        SEMI_SWAP.remove(player.getUUID());
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 0.8f,
                1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.mechanical_rifle_mk2.magazine_swap_start",
                                MAGAZINE_SWAP_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    private static void completeMagazineSwap(ServerPlayer player, ItemStack rifle) {
        int bestSlot = findBestMagazineSlot(player);
        if (bestSlot < 0) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.mechanical_rifle_mk2.no_magazine")
                            .withStyle(ChatFormatting.RED),
                    true);
            return;
        }

        ItemStack magazine = player.getInventory().getItem(bestSlot);
        int gunAmmo = MechanicalRifleItem.getShotsRemaining(rifle, player);
        int magAmmo = MagazineItem.getAmmoRemaining(magazine);
        int effMax = MechanicalRifleItem.getEffectiveMaxShots(player);

        int loadIntoGun = Math.min(magAmmo, effMax);
        int storeIntoMag = Math.max(0, Math.min(MagazineItem.MAX_AMMO, gunAmmo));

        rifle.setDamageValue(Math.max(0, rifle.getMaxDamage() - loadIntoGun));
        magazine.setDamageValue(Math.max(0, magazine.getMaxDamage() - storeIntoMag));

        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 1f,
                1.05f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.mechanical_rifle_mk2.magazine_swapped",
                                loadIntoGun, storeIntoMag)
                        .withStyle(ChatFormatting.GREEN),
                true);
    }

    private static int findBestMagazineSlot(ServerPlayer player) {
        int bestSlot = -1;
        int bestAmmo = -1;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack inv = player.getInventory().getItem(i);
            if (!MagazineItem.isMagazine(inv)) {
                continue;
            }
            int ammo = MagazineItem.getAmmoRemaining(inv);
            if (ammo > bestAmmo) {
                bestAmmo = ammo;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    /** 射手步枪 QH2：开始 2 秒射手步枪弹夹更换。 */
    private static boolean tryStartSemiAutoMagazineSwap(ServerPlayer player) {
        if (SWAP_REMAINING.containsKey(player.getUUID())) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_rifle_mk2.magazine_swap_busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }
        if (findBestSemiAutoRifleMagazineSlot(player) < 0) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_rifle_mk2.no_magazine")
                            .withStyle(ChatFormatting.RED),
                    true);
            return false;
        }
        SWAP_REMAINING.put(player.getUUID(), MAGAZINE_SWAP_TICKS);
        SEMI_SWAP.add(player.getUUID());
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 0.8f,
                1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.semi_auto_rifle_mk2.magazine_swap_start",
                                MAGAZINE_SWAP_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    private static void completeSemiAutoMagazineSwap(ServerPlayer player, ItemStack rifle) {
        int bestSlot = findBestSemiAutoRifleMagazineSlot(player);
        if (bestSlot < 0) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_rifle_mk2.no_magazine")
                            .withStyle(ChatFormatting.RED),
                    true);
            return;
        }
        ItemStack magazine = player.getInventory().getItem(bestSlot);
        int gunAmmo = SemiAutoRifleItem.getShotsRemaining(rifle, player);
        int magAmmo = SemiAutoRifleMagazineItem.getAmmoRemaining(magazine);
        int loadIntoGun = Math.min(magAmmo, SemiAutoRifleItem.MAX_SHOTS);
        int storeIntoMag = Math.max(0, Math.min(SemiAutoRifleMagazineItem.MAX_AMMO, gunAmmo));
        rifle.setDamageValue(Math.max(0, rifle.getMaxDamage() - loadIntoGun));
        magazine.setDamageValue(Math.max(0, magazine.getMaxDamage() - storeIntoMag));
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 1f,
                1.05f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.semi_auto_rifle_mk2.magazine_swapped",
                                loadIntoGun, storeIntoMag)
                        .withStyle(ChatFormatting.GREEN),
                true);
    }

    private static int findBestSemiAutoRifleMagazineSlot(ServerPlayer player) {
        int bestSlot = -1;
        int bestAmmo = -1;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack inv = player.getInventory().getItem(i);
            if (!SemiAutoRifleMagazineItem.isSemiAutoRifleMagazine(inv)) {
                continue;
            }
            int ammo = SemiAutoRifleMagazineItem.getAmmoRemaining(inv);
            if (ammo > bestAmmo) {
                bestAmmo = ammo;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private static boolean isMagazineSwapGun(ItemStack stack) {
        return MechanicalRifleItem.isQh2(stack) || SemiAutoRifleItem.isQh2(stack);
    }

    private static String swapPrefix(boolean semiAutoQh2) {
        return semiAutoQh2 ? "item.qihai.semi_auto_rifle_mk2" : "item.qihai.mechanical_rifle_mk2";
    }

    public static void cancel(ServerPlayer player, boolean message) {
        UUID id = player.getUUID();
        boolean cancelledReload = RELOAD_REMAINING.remove(id) != null;
        boolean cancelledSwap = SWAP_REMAINING.remove(id) != null;
        boolean semiSwap = SEMI_SWAP.remove(id);
        if (!message || (!cancelledReload && !cancelledSwap)) {
            return;
        }
        ItemStack main = player.getMainHandItem();
        if (cancelledSwap || isMagazineSwapGun(main)) {
            player.displayClientMessage(
                    Component.translatable(swapPrefix(semiSwap || SemiAutoRifleItem.isQh2(main))
                            + ".magazine_swap_cancel")
                            .withStyle(ChatFormatting.RED),
                    true);
        } else {
            player.displayClientMessage(
                    Component.translatable(reloadCancelKey(main))
                            .withStyle(ChatFormatting.RED),
                    true);
        }
    }

    /** 若正在换弹，立刻减少剩余时间（用于群体超载等瞬时加速；不含 QH2 弹夹更换）。 */
    public static void reduceRemaining(ServerPlayer player, int ticks) {
        if (player == null || ticks <= 0) {
            return;
        }
        RELOAD_REMAINING.computeIfPresent(player.getUUID(),
                (id, left) -> Math.max(1, left - ticks));
    }

    private static void completeReload(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!isTimedReloadRifle(stack)) {
            return;
        }
        int effMax = effectiveMaxShots(stack, player);
        stack.setDamageValue(Math.max(0, stack.getMaxDamage() - effMax));
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 1f,
                1.1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable(langPrefix(stack) + ".reloaded")
                        .withStyle(ChatFormatting.GREEN),
                true);
    }
}
