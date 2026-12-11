package io.qihai.content.item;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * 公共物品类访问客户端能力的回调桥（由 {@code QihaiClient} 在客户端初始化期注入），
 * 避免通用包直接引用 {@code ClientPlayNetworking} 或 {@code io.qihai.client.*} 导致专用服类加载隐患。
 */
public final class QihaiClientHooks {

    private static volatile Consumer<CustomPacketPayload> c2sSender = payload -> {};
    private static volatile BooleanSupplier adminSelfAuthorized = () -> false;
    private static volatile Consumer<Player> forceStopSprint = MechanicalRifleSprint::stopSprint;

    private QihaiClientHooks() {
    }

    public static void register(
            Consumer<CustomPacketPayload> sender,
            BooleanSupplier adminAuth,
            Consumer<Player> stopSprint) {
        c2sSender = sender != null ? sender : payload -> {};
        adminSelfAuthorized = adminAuth != null ? adminAuth : () -> false;
        forceStopSprint = stopSprint != null ? stopSprint : MechanicalRifleSprint::stopSprint;
    }

    public static void sendToServer(CustomPacketPayload payload) {
        if (payload != null) {
            c2sSender.accept(payload);
        }
    }

    public static boolean isAdminSelfAuthorized() {
        return adminSelfAuthorized.getAsBoolean();
    }

    public static void forceStopSprint(Player player) {
        if (player != null) {
            forceStopSprint.accept(player);
        }
    }
}
