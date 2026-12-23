package io.qihai.role.lasthope;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import io.qihai.register.QihaiRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 救赎时刻期间：除「最后的希望」外，速度、海豚的恩惠与脚部深海探索者附魔不生效
 * （药水由 tick 清除 + {@code addEffect} 拦截；深海探索者暂时剥离脚部附魔，时刻结束还原）。
 */
public final class LastHopeEffectSuppressHandler {

    /** 被暂时剥离深海探索者前的原靴子（含附魔）。 */
    private static final Map<UUID, ItemStack> MUTED_BOOTS = new ConcurrentHashMap<>();

    private LastHopeEffectSuppressHandler() {
    }

    public static void register() {
        // START：在本 tick 实体行动前清掉上一 tick 装备尾迹
        ServerTickEvents.START_SERVER_TICK.register(LastHopeEffectSuppressHandler::stripAll);
        // END：实体 inventoryTick 后再清一次，避免装备效果残留到下 tick
        ServerTickEvents.END_SERVER_TICK.register(LastHopeEffectSuppressHandler::stripAll);
    }

    /**
     * 是否应拦截/清除该实体的速度、海豚恩惠或深海探索者。
     * 仅救赎时刻、且目标不是存活的「最后的希望」。
     */
    public static boolean shouldSuppress(@Nullable LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        if (!LastHopeRedemptionHandler.isActive()) {
            return false;
        }
        if (!PlayerParticipation.isActive(player)) {
            return false;
        }
        if (QihaiRoles.LAST_HOPE == null) {
            return true;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game == null || !game.isRole(player, QihaiRoles.LAST_HOPE);
    }

    /** 装备 / 技能试图施加时调用：拦截速度与海豚恩惠。 */
    public static boolean shouldBlockAdd(@Nullable LivingEntity entity, @Nullable MobEffectInstance instance) {
        if (instance == null || !shouldSuppress(entity)) {
            return false;
        }
        return instance.is(MobEffects.MOVEMENT_SPEED) || instance.is(MobEffects.DOLPHINS_GRACE);
    }

    /** 希望时刻结束：还原所有被暂时剥离深海探索者的靴子。 */
    public static void restoreAll(MinecraftServer server) {
        if (server == null) {
            MUTED_BOOTS.clear();
            return;
        }
        for (Map.Entry<UUID, ItemStack> entry : MUTED_BOOTS.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            restoreBoots(player, entry.getValue());
        }
        MUTED_BOOTS.clear();
    }

    private static void stripAll(MinecraftServer server) {
        if (!LastHopeRedemptionHandler.isActive()) {
            if (!MUTED_BOOTS.isEmpty()) {
                restoreAll(server);
            }
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!GameUtils.isGameRunning(player)) {
                continue;
            }
            if (!shouldSuppress(player)) {
                // 已成为最后的希望等：若曾被压制则还原
                ItemStack saved = MUTED_BOOTS.remove(player.getUUID());
                if (saved != null) {
                    restoreBoots(player, saved);
                }
                continue;
            }
            if (player.hasEffect(MobEffects.MOVEMENT_SPEED)) {
                player.removeEffect(MobEffects.MOVEMENT_SPEED);
            }
            if (player.hasEffect(MobEffects.DOLPHINS_GRACE)) {
                player.removeEffect(MobEffects.DOLPHINS_GRACE);
            }
            muteDepthStrider(player);
        }
    }

    private static void muteDepthStrider(ServerPlayer player) {
        ItemStack feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (feet.isEmpty() || !hasDepthStrider(feet)) {
            return;
        }
        UUID id = player.getUUID();
        ItemStack saved = MUTED_BOOTS.get(id);
        if (saved == null) {
            MUTED_BOOTS.put(id, feet.copy());
        } else if (!ItemStack.isSameItem(saved, feet)) {
            // 中途换靴：先归还原靴，再跟踪新靴
            if (!player.getInventory().add(saved.copy())) {
                player.drop(saved.copy(), false);
            }
            MUTED_BOOTS.put(id, feet.copy());
        }
        ItemStack stripped = feet.copy();
        stripDepthStrider(stripped);
        player.setItemSlot(EquipmentSlot.FEET, stripped);
    }

    private static void restoreBoots(ServerPlayer player, ItemStack saved) {
        if (saved == null || saved.isEmpty()) {
            return;
        }
        ItemStack current = player.getItemBySlot(EquipmentSlot.FEET);
        // 仍穿着同种靴子：还原附魔（保留当前耐久等变化时优先用 saved 整件，避免附魔丢失）
        if (current.isEmpty() || ItemStack.isSameItem(current, saved)) {
            player.setItemSlot(EquipmentSlot.FEET, saved.copy());
            return;
        }
        // 已换靴：把原靴塞回背包，满则掉落
        if (!player.getInventory().add(saved.copy())) {
            player.drop(saved.copy(), false);
        }
    }

    private static boolean hasDepthStrider(ItemStack stack) {
        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var entry : enchants.entrySet()) {
            if (entry.getKey().is(Enchantments.DEPTH_STRIDER)) {
                return true;
            }
        }
        return false;
    }

    private static void stripDepthStrider(ItemStack stack) {
        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchants.isEmpty()) {
            return;
        }
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        boolean removed = false;
        for (var entry : enchants.entrySet()) {
            if (entry.getKey().is(Enchantments.DEPTH_STRIDER)) {
                removed = true;
                continue;
            }
            mutable.set(entry.getKey(), entry.getIntValue());
        }
        if (!removed) {
            return;
        }
        ItemEnchantments next = mutable.toImmutable();
        if (next.isEmpty()) {
            stack.remove(DataComponents.ENCHANTMENTS);
        } else {
            stack.set(DataComponents.ENCHANTMENTS, next);
        }
    }
}
