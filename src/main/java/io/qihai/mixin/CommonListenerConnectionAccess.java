package io.qihai.mixin;

import net.minecraft.network.Connection;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读取 Play 处理器上的 {@link Connection}，用于人偶进服后替换假监听。 */
@Mixin(ServerCommonPacketListenerImpl.class)
public interface CommonListenerConnectionAccess {

    @Accessor("connection")
    Connection qihai$getConnection();
}
