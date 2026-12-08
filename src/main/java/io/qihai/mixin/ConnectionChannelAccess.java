package io.qihai.mixin;

import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 给训练人偶假连接塞入 EmbeddedChannel。 */
@Mixin(Connection.class)
public interface ConnectionChannelAccess {

    @Accessor("channel")
    Channel qihai$getChannel();

    @Accessor("channel")
    void qihai$setChannel(Channel channel);
}
