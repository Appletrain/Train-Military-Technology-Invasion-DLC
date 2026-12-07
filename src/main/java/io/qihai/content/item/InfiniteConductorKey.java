package io.qihai.content.item;

import io.wifi.starrailexpress.event.AllowPlayerOpenLockedDoor;
import io.wifi.starrailexpress.game.GameConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Unbreakable;
import org.agmas.noellesroles.init.ModItems;

/**
 * 无限使用的乘务员钥匙（基于 {@link ModItems#MASTER_KEY_P}）：开门后 10 秒冷却。
 */
public final class InfiniteConductorKey {

    public static final String TAG = "qihai_infinite_conductor_key";
    private static final int OPEN_COOLDOWN_TICKS = GameConstants.getInTicks(0, 10);

    private InfiniteConductorKey() {
    }

    public static void register() {
        AllowPlayerOpenLockedDoor.EVENT.register(entity -> {
            if (!(entity instanceof ServerPlayer player)) {
                return false;
            }
            ItemStack stack = player.getMainHandItem();
            if (!isInfiniteConductorKey(stack)) {
                return false;
            }
            if (player.getCooldowns().isOnCooldown(stack.getItem())) {
                return false;
            }
            player.getCooldowns().addCooldown(stack.getItem(), OPEN_COOLDOWN_TICKS);
            return true;
        });
    }

    public static ItemStack create() {
        ItemStack stack = new ItemStack(ModItems.MASTER_KEY_P);
        stack.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        CompoundTag tag = new CompoundTag();
        CustomData existing = stack.get(DataComponents.CUSTOM_DATA);
        if (existing != null) {
            tag = existing.copyTag();
        }
        tag.putBoolean(TAG, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_NAME,
                Component.translatable("item.qihai.infinite_conductor_key")
                        .withStyle(ChatFormatting.AQUA));
        return stack;
    }

    public static boolean isInfiniteConductorKey(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.is(ModItems.MASTER_KEY_P)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return false;
        }
        return data.copyTag().getBoolean(TAG);
    }

    public static boolean hasKey(Player player) {
        if (player == null) {
            return false;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (isInfiniteConductorKey(player.getInventory().getItem(i))) {
                return true;
            }
        }
        return isInfiniteConductorKey(player.containerMenu.getCarried());
    }

    public static void grantIfAbsent(ServerPlayer player) {
        if (player == null || hasKey(player)) {
            return;
        }
        ItemStack key = create();
        if (!player.getInventory().add(key)) {
            player.drop(key, false);
        }
    }
}
