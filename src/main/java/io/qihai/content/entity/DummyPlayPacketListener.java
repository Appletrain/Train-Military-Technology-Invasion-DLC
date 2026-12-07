package io.qihai.content.entity;

import io.qihai.mixin.CommonListenerConnectionAccess;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** 假人用的 Play 处理器：不下发数据包，忽略普通踢人。 */
public class DummyPlayPacketListener extends ServerGamePacketListenerImpl {

    public DummyPlayPacketListener(MinecraftServer server, Connection connection, ServerPlayer player,
                                   CommonListenerCookie cookie) {
        super(server, connection, player, cookie);
    }

    /** 进服后再换监听，不占用 Carpet 已 Redirect 的 {@code NEW ServerGamePacketListenerImpl}。 */
    public static void installAfterJoin(ServerPlayer player) {
        if (player == null || player.connection instanceof DummyPlayPacketListener) {
            return;
        }
        Connection connection = ((CommonListenerConnectionAccess) player.connection).qihai$getConnection();
        new DummyPlayPacketListener(
                player.server,
                connection,
                player,
                new CommonListenerCookie(player.getGameProfile(), 0, player.clientInformation(), false));
    }

    @Override
    public void send(Packet<?> packet) {
    }

    @Override
    public void disconnect(Component reason) {
        if (!(reason.getContents() instanceof TranslatableContents contents)) {
            return;
        }
        String key = contents.getKey();
        if ("multiplayer.disconnect.idling".equals(key)
                || "multiplayer.disconnect.duplicate_login".equals(key)) {
            if (this.player instanceof TrainingDummyFakePlayer dummy) {
                dummy.removeDummy();
            }
        }
    }
}
