package io.qihai.client;

import io.qihai.content.item.MechanicalRifleItem;
import io.qihai.network.MechanicalRifleReloadPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import io.wifi.starrailexpress.client.InputHandler;

/**
 * 机械步枪换弹：复用狙击枪/半自动手枪换弹键（默认 R）。
 */
public final class MechanicalRifleKeybinds {

    private MechanicalRifleKeybinds() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(MechanicalRifleKeybinds::onClientTick);
    }

    private static void onClientTick(Minecraft client) {
        if (client.player == null || client.level == null || client.screen != null) {
            return;
        }
        if (!MechanicalRifleItem.isMechanicalRifle(client.player.getMainHandItem())) {
            return;
        }
        if (isFiring(client.player)) {
            forceStopSprint(client.player);
        }
        while (InputHandler.sniperReloadKeybind.consumeClick()) {
            ClientPlayNetworking.send(new MechanicalRifleReloadPayload());
        }
    }

    /** 主手机械步枪，且按住使用键并能够射击或仍在射击冷却中。 */
    public static boolean isFiring(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != player || mc.options == null) {
            return false;
        }
        ItemStack stack = player.getMainHandItem();
        if (!MechanicalRifleItem.isMechanicalRifle(stack) || !mc.options.keyUse.isDown()) {
            return false;
        }
        return MechanicalRifleItem.canShoot(stack, player)
                || player.getCooldowns().isOnCooldown(stack.getItem());
    }

    /** 立刻停下奔跑，并通知服务端，避免本刻移动包仍带着冲刺。 */
    public static void forceStopSprint(Player player) {
        if (!(player instanceof LocalPlayer local) || !local.isSprinting()) {
            return;
        }
        local.setSprinting(false);
        local.connection.send(new ServerboundPlayerCommandPacket(
                local, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
    }
}
