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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * 弹夹手持计时压弹通用追踪器（消除步枪弹夹 / 射手步枪弹夹 / 手枪弹夹三份重复状态机）。
 */
public final class TimedMagazineRefillTracker {

    private static final List<TimedMagazineRefillTracker> INSTANCES = new CopyOnWriteArrayList<>();

    private final int baseRefillTicks;
    private final int maxAmmo;
    private final boolean supportsGroupOverloadSpeedup;
    private final String langPrefix;
    private final Predicate<ItemStack> stackMatcher;
    private final ToIntFunction<ItemStack> ammoReader;
    private final Map<UUID, Integer> refillRemaining = new ConcurrentHashMap<>();
    private boolean registered;

    TimedMagazineRefillTracker(
            int baseRefillTicks,
            int maxAmmo,
            boolean supportsGroupOverloadSpeedup,
            String langPrefix,
            Predicate<ItemStack> stackMatcher,
            ToIntFunction<ItemStack> ammoReader) {
        this.baseRefillTicks = baseRefillTicks;
        this.maxAmmo = maxAmmo;
        this.supportsGroupOverloadSpeedup = supportsGroupOverloadSpeedup;
        this.langPrefix = langPrefix;
        this.stackMatcher = stackMatcher;
        this.ammoReader = ammoReader;
        INSTANCES.add(this);
    }

    synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (refillRemaining.isEmpty()) {
                return;
            }
            Iterator<Map.Entry<UUID, Integer>> it = refillRemaining.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Integer> entry = it.next();
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player == null) {
                    it.remove();
                    continue;
                }
                if (!stackMatcher.test(player.getMainHandItem())) {
                    it.remove();
                    player.displayClientMessage(
                            Component.translatable(langPrefix + ".refill_cancel")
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
                                Component.translatable(langPrefix + ".refill_progress",
                                        (left + 19) / 20).withStyle(ChatFormatting.AQUA),
                                true);
                    }
                }
            }
        });
    }

    boolean isRefilling(ServerPlayer player) {
        return player != null && refillRemaining.containsKey(player.getUUID());
    }

    int getRefillTicks(ServerPlayer player) {
        int ticks = baseRefillTicks;
        if (supportsGroupOverloadSpeedup && AndersonGroupOverloadBuff.isActive(player)) {
            ticks = Math.max(1, ticks - AndersonGroupOverloadBuff.MAGAZINE_REFILL_SPEEDUP_TICKS);
        }
        return ticks;
    }

    void reduceRemaining(ServerPlayer player, int ticks) {
        if (player == null || ticks <= 0) {
            return;
        }
        refillRemaining.computeIfPresent(player.getUUID(),
                (id, left) -> Math.max(1, left - ticks));
    }

    boolean tryStart(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stackMatcher.test(stack)) {
            return false;
        }
        if (ammoReader.applyAsInt(stack) >= maxAmmo) {
            player.displayClientMessage(
                    Component.translatable(langPrefix + ".refill_full")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }
        if (isRefilling(player)) {
            player.displayClientMessage(
                    Component.translatable(langPrefix + ".refill_busy")
                            .withStyle(ChatFormatting.YELLOW),
                    true);
            return false;
        }

        int refillTicks = getRefillTicks(player);
        refillRemaining.put(player.getUUID(), refillTicks);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 0.7f,
                0.95f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable(langPrefix + ".refill_start", refillTicks / 20)
                        .withStyle(ChatFormatting.AQUA),
                true);
        return true;
    }

    void cancel(ServerPlayer player, boolean message) {
        if (player == null) {
            return;
        }
        if (refillRemaining.remove(player.getUUID()) != null && message) {
            player.displayClientMessage(
                    Component.translatable(langPrefix + ".refill_cancel")
                            .withStyle(ChatFormatting.RED),
                    true);
        }
    }

    private void completeRefill(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!stackMatcher.test(stack)) {
            return;
        }
        stack.setDamageValue(0);
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.PLAYERS, 1f,
                1.1f + player.getRandom().nextFloat() * 0.1f - 0.05f);
        player.displayClientMessage(
                Component.translatable(langPrefix + ".refilled", maxAmmo)
                        .withStyle(ChatFormatting.GREEN),
                true);
    }

    public static void clearPlayerAll(UUID playerId) {
        if (playerId == null) {
            return;
        }
        for (TimedMagazineRefillTracker tracker : INSTANCES) {
            tracker.refillRemaining.remove(playerId);
        }
    }

    public static void clearAllTrackers() {
        for (TimedMagazineRefillTracker tracker : INSTANCES) {
            tracker.refillRemaining.clear();
        }
    }
}
