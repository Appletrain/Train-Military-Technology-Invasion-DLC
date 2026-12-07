package io.qihai.client;

import io.qihai.content.item.SemiAutoRifleItem;
import io.qihai.network.MechanicalRifleReloadPayload;
import io.wifi.starrailexpress.client.InputHandler;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;

/**
 * 射手步枪：按住左键射击（射速同机械步枪）；R 换弹（12 秒，复用机械步枪换弹逻辑）。
 */
@Environment(EnvType.CLIENT)
public final class SemiAutoRifleClientHandler {

    private SemiAutoRifleClientHandler() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SemiAutoRifleClientHandler::tick);
    }

    private static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.level == null || client.screen != null) {
            return;
        }
        if (!SemiAutoRifleItem.isSemiAutoRifle(player.getMainHandItem())) {
            return;
        }

        long window = client.getWindow().getWindow();
        boolean leftDown = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        if (leftDown) {
            SemiAutoRifleItem.tryShootFromKeybind(player);
        }

        while (InputHandler.sniperReloadKeybind.consumeClick()) {
            ClientPlayNetworking.send(new MechanicalRifleReloadPayload());
        }
    }
}
