package io.qihai.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.qihai.content.admin.AdminPanelCommandKey;
import io.qihai.content.item.AdminPanelItem;
import io.qihai.network.AdminPanelCommandOpenC2SPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * 客户端指令：{@code /qihai Control Panel <密钥>}。
 * 不需要 OP，也不需要手持管理面板。密钥是普通参数，不注册为字面量，因此 Tab 不会补全。
 */
@Environment(EnvType.CLIENT)
public final class QihaiClientCommands {

    private QihaiClientCommands() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommandManager.literal("qihai")
                    .then(ClientCommandManager.literal("Control")
                            .then(ClientCommandManager.literal("Panel")
                                    .then(ClientCommandManager.argument("key", StringArgumentType.word())
                                            .executes(QihaiClientCommands::execute)))));
        });
    }

    private static int execute(com.mojang.brigadier.context.CommandContext<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> context) {
        String key = StringArgumentType.getString(context, "key");
        if (!AdminPanelCommandKey.matches(key)) {
            return 0;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null
                || !ClientPlayNetworking.canSend(AdminPanelCommandOpenC2SPayload.ID)) {
            return 0;
        }
        if (!AdminPanelItem.isAuthorized(client.player, client.level)) {
            AdminPanelItem.notifyDenied(client.player);
            return 0;
        }
        ClientPlayNetworking.send(new AdminPanelCommandOpenC2SPayload(key));
        return 1;
    }
}
