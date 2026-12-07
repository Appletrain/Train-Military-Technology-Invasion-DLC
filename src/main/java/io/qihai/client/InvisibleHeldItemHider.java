package io.qihai.client;

import io.wifi.starrailexpress.event.AllowItemShowInHand;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/**
 * 玩家对当前观察者隐身时，主手与副手物品一并隐藏（含第一人称与第三人称手持层）。
 */
@Environment(EnvType.CLIENT)
public final class InvisibleHeldItemHider {

    private InvisibleHeldItemHider() {
    }

    public static void register() {
        AllowItemShowInHand.EVENT.register((player, itemStack, mainHand) -> {
            var viewer = Minecraft.getInstance().player;
            if (viewer != null && player.isInvisibleTo(viewer)) {
                return ItemStack.EMPTY;
            }
            return null;
        });
    }
}
