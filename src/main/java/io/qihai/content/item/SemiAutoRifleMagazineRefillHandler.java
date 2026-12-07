package io.qihai.content.item;

import io.qihai.role.AndersonGroupOverloadBuff;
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
 * 射手步枪弹夹装填：手持右键开始，固定 {@link #REFILL_TICKS}（30 秒）后装至满弹（15 发）；
 * 不论当前剩余多少发，耗时均为 30 秒。主手离开弹夹则中断并需重新装填。
 * 群体超载生效时开始的压弹减少 15 秒，并在开始时锁定。
 */
public final class SemiAutoRifleMagazineRefillHandler {

    /** 30 秒 = 600 tick */
    public static final int REFILL_TICKS = 600;

    private static final Map<UUID, Integer> REFILL_REMAINING = new ConcurrentHashMap<>();

    private SemiAutoRifleMagazineRefillHandler() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (REFILL_REMAINING.isEmpty()) {
                return;
            }
            Iterator<Map.Entry<UUID, Integer>> it = REFILL_REMAINING.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Integer> entry = it.next();
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player == null) {
                    it.remove();
                    continue;
                }
                if (!SemiAutoRifleMagazineItem.isSemiAutoRifleMagazine(player.getMainHandItem())) {
                    it.remove();
                    player.displayClientMessage(
                            Component.translatable("item.qihai.semi_auto_rifle_magazine.refill_cancel")
                                    .withStyle(ChatFormatting.RED),
                            true);
                    continue;
                }

                int left = entry.getValue() - 1;
                if (left <= 0) {
                    it.remove();
                    completeRefill(player);
                } else {
                    entry.setValue(left);
                    if (left % 20 == 0) {
                        player.displayClientMessage(
                                Component.translatable("item.qihai.semi_auto_rifle_magazine.refill_progress",
                                        (left + 19) / 20).withStyle(ChatFormatting.AQUA),
                                true);
                    }
                }
            }
        });
    }

    public static boolean isRefilling(ServerPlayer player) {
        return REFILL_REMAINING.containsKey(player.getUUID());
    }

    /** 本次压弹耗时。群体超载生效则少 15 秒，并在开始时写入剩余时间。 */
    public static int getRefillTicks(ServerPlayer player) {
        int ticks = REFILL_TICKS;
        if (AndersonGroupOverloadBuff.isActive(player)) {
            ticks = Math.max(1, ticks - AndersonGroupOverloadBuff.MAGAZINE_REFILL_SPEEDUP_TICKS);
        }
        return ticks;
    }

    /** 正在压弹时立刻减少剩余时间（技能生效时，已开始的压弹同样减少 15 秒）。 */
    public static void reduceRemaining(ServerPlayer player, int ticks) {
        if (player == null || ticks <= 0) {
            return;
        }
        REFILL_REMAINING.computeIfPresent(player.getUUID(),
                (id, left) -> Math.max(1, left - ticks));
    }

    /**
     * 开始装填。已满或不在主手弹夹则失败；已在装填中则提示。
     *
     * @return true 若已开始装填
     */
    public static boolean tryStart(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!SemiAutoRifleMagazineItem.isSemiAutoRifleMagazine(stack)) {
            return false;
        }
        if (SemiAutoRifleMagazineItem.getAmmoRemaining(stack) >= SemiAutoRifleMagazineItem.MAX_AMMO) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_rifle_magazine.refill_full")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }
        if (isRefilling(player)) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_rifle_magazine.refill_busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        int refillTicks = getRefillTicks(player);
        REFILL_REMAINING.put(player.getUUID(), refillTicks);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 0.7f,
                0.95f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.semi_auto_rifle_magazine.refill_start", refillTicks / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    public static void cancel(ServerPlayer player, boolean message) {
        if (REFILL_REMAINING.remove(player.getUUID()) != null && message) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.semi_auto_rifle_magazine.refill_cancel")
                            .withStyle(ChatFormatting.RED),
                    true);
        }
    }

    private static void completeRefill(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!SemiAutoRifleMagazineItem.isSemiAutoRifleMagazine(stack)) {
            return;
        }
        stack.setDamageValue(0);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 1f,
                1.1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.semi_auto_rifle_magazine.refilled",
                                SemiAutoRifleMagazineItem.MAX_AMMO)
                        .withStyle(ChatFormatting.GREEN),
                true);
    }
}
