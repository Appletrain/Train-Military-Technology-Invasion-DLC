package io.qihai.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 客户端 S2C 包会话代际守卫：防止断线/切服瞬间尚在主线程队列中的旧 S2C 任务污染新会话或空指针。
 */
@Environment(EnvType.CLIENT)
public final class QihaiClientNetGuard {

    private static final AtomicLong SESSION_GENERATION = new AtomicLong(1L);
    private static boolean registered;

    private QihaiClientNetGuard() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        ClientPlayConnectionEvents.INIT.register((handler, client) -> SESSION_GENERATION.incrementAndGet());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SESSION_GENERATION.incrementAndGet());
    }

    public static void execute(ClientPlayNetworking.Context context, Runnable action) {
        if (context == null || action == null) {
            return;
        }
        Minecraft client = context.client();
        long expectedGen = SESSION_GENERATION.get();
        ClientPacketListener expectedConnection = client.getConnection();
        client.execute(() -> {
            if (SESSION_GENERATION.get() != expectedGen) {
                return;
            }
            ClientPacketListener current = client.getConnection();
            if (current == null || (expectedConnection != null && current != expectedConnection)) {
                return;
            }
            action.run();
        });
    }
}
