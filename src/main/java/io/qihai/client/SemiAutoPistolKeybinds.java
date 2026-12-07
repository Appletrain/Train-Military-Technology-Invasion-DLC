package io.qihai.client;

import io.qihai.content.item.SemiAutoPistolItem;
import io.qihai.network.SemiAutoPistolReloadPayload;
import io.wifi.starrailexpress.client.InputHandler;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * 半自动手枪按键：复用主模组狙击枪换弹键（默认 R）更换弹药；
 * 并处理 QH2 型「松开右键后才能再射」。
 */
public final class SemiAutoPistolKeybinds {

    private SemiAutoPistolKeybinds() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SemiAutoPistolKeybinds::onClientTick);
    }

    private static void onClientTick(Minecraft client) {
        if (client.player == null || client.level == null) {
            return;
        }
        SemiAutoPistolItem.clientTickUseHeld(client.options.keyUse.isDown());
        if (client.screen != null) {
            return;
        }
        if (!SemiAutoPistolItem.isSemiAutoPistol(client.player.getMainHandItem())) {
            return;
        }
        while (InputHandler.sniperReloadKeybind.consumeClick()) {
            ClientPlayNetworking.send(new SemiAutoPistolReloadPayload());
        }
    }
}
