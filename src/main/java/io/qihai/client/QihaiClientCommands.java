package io.qihai.client;

import io.qihai.content.item.AdminPanelItem;
import io.qihai.network.AdminPanelOpenC2SPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * 客户端快捷指令：{@code /qihai panel}。
 * 发送打开请求包并由服务端 {@code AdminPanelAccess.canUse} 统一鉴权（无隐藏硬编码密钥）。
 */
@Environment(EnvType.CLIENT)
public final class QihaiClientCommands {

    private QihaiClientCommands() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("qihai")
                    .then(ClientCommandManager.literal("panel")
                            .executes(QihaiClientCommands::execute)));
        });
    }

    private static int execute(com.mojang.brigadier.context.CommandContext<FabricClientCommandSource> context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null
                || !ClientPlayNetworking.canSend(AdminPanelOpenC2SPayload.ID)) {
            return 0;
        }
        if (!AdminPanelItem.isAuthorized(client.player, client.level)) {
            AdminPanelItem.notifyDenied(client.player);
            return 0;
        }
        ClientPlayNetworking.send(new AdminPanelOpenC2SPayload());
        return 1;
    }
}

