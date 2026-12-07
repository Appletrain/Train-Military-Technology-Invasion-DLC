package io.qihai.client;

import io.qihai.network.FalconRemoteLinkRespondC2SPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import org.agmas.noellesroles.client.NoellesrolesClient;

/**
 * 死亡玩家响应猎鹰远程链接：复用主模组技能键（默认 G），不新注册按键。
 */
public final class FalconRemoteLinkKeybinds {

    private static boolean wasAbilityDown;

    private FalconRemoteLinkKeybinds() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(FalconRemoteLinkKeybinds::onClientTick);
    }

    private static void onClientTick(Minecraft client) {
        if (client.player == null || client.level == null || client.screen != null) {
            wasAbilityDown = false;
            return;
        }
        boolean down = NoellesrolesClient.abilityBind.isDown();
        if (down && !wasAbilityDown && client.player.isSpectator()) {
            ClientPlayNetworking.send(new FalconRemoteLinkRespondC2SPayload());
        }
        wasAbilityDown = down;
    }
}
