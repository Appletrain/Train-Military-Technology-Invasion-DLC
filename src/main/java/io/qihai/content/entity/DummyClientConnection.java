package io.qihai.content.entity;

import io.netty.channel.Channel;
import io.netty.channel.embedded.EmbeddedChannel;
import io.qihai.mixin.ConnectionChannelAccess;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

/**
 * Carpet 式假连接：占着服务端 Connection，但不把包发到真实客户端。
 * {@link #setupInboundProtocol} 必须空实现，否则 1.21 会校验
 * CLIENTBOUND 连接不能挂 SERVERBOUND 的 Play 监听。
 */
public class DummyClientConnection extends Connection {

    public DummyClientConnection(PacketFlow flow) {
        super(flow);
        ((ConnectionChannelAccess) this).qihai$setChannel(new EmbeddedChannel());
    }

    @Override
    public void tick() {
    }

    @Override
    public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> protocol, T listener) {
    }

    @Override
    public void setupOutboundProtocol(ProtocolInfo<?> protocol) {
    }

    @Override
    public void setListenerForServerboundHandshake(PacketListener listener) {
    }

    @Override
    public void send(Packet<?> packet) {
    }

    @Override
    public void send(Packet<?> packet, PacketSendListener listener) {
    }

    @Override
    public void send(Packet<?> packet, PacketSendListener listener, boolean flush) {
    }

    @Override
    public void setReadOnly() {
    }

    @Override
    public void handleDisconnection() {
        closeChannel();
    }

    /** 显式关闭并释放假人持有的 EmbeddedChannel，防止缓冲区与流水线泄漏。 */
    public void closeChannel() {
        Channel channel = ((ConnectionChannelAccess) this).qihai$getChannel();
        if (channel == null) {
            return;
        }
        try {
            if (channel instanceof EmbeddedChannel embedded) {
                embedded.finishAndReleaseAll();
            } else if (channel.isOpen()) {
                channel.close();
            }
        } catch (Exception ignored) {
        }
    }
}
