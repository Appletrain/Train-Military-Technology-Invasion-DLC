package io.qihai.content.item;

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
 * 手枪弹夹装填：手持右键开始，固定 {@link #REFILL_TICKS}（15 秒）后装至满弹（7 发）；
 * 不论当前剩余多少发，耗时均为 15 秒。主手离开手枪弹夹则中断并需重新装填。
 */
public final class PistolMagazineRefillHandler {

    /** 15 秒 = 300 tick */
    public static final int REFILL_TICKS = 300;

    private static final Map<UUID, Integer> REFILL_REMAINING = new ConcurrentHashMap<>();

    private PistolMagazineRefillHandler() {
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
                if (!PistolMagazineItem.isPistolMagazine(player.getMainHandItem())) {
                    it.remove();
                    player.displayClientMessage(
                            Component.translatable("item.qihai.pistol_magazine.refill_cancel")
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
                                Component.translatable("item.qihai.pistol_magazine.refill_progress",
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

    /**
     * 开始装填。已满或不在主手手枪弹夹则失败；已在装填中则提示。
     *
     * @return true 若已开始装填
     */
    public static boolean tryStart(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!PistolMagazineItem.isPistolMagazine(stack)) {
            return false;
        }
        if (PistolMagazineItem.getAmmoRemaining(stack) >= PistolMagazineItem.MAX_AMMO) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.pistol_magazine.refill_full")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }
        if (isRefilling(player)) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.pistol_magazine.refill_busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        REFILL_REMAINING.put(player.getUUID(), REFILL_TICKS);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 0.7f,
                0.95f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.pistol_magazine.refill_start", REFILL_TICKS / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    public static void cancel(ServerPlayer player, boolean message) {
        if (REFILL_REMAINING.remove(player.getUUID()) != null && message) {
            player.displayClientMessage(
                    Component.translatable("item.qihai.pistol_magazine.refill_cancel")
                            .withStyle(ChatFormatting.RED),
                    true);
        }
    }

    private static void completeRefill(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!PistolMagazineItem.isPistolMagazine(stack)) {
            return;
        }
        stack.setDamageValue(0);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 1f,
                1.1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable("item.qihai.pistol_magazine.refilled", PistolMagazineItem.MAX_AMMO)
                        .withStyle(ChatFormatting.GREEN),
                true);
    }
}
