package io.qihai.mixin;

import io.qihai.content.item.TrainingGroundIsolation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 玩家 tick（含物品使用、角色 serverTick）期间标记自身为训练场查询施法者。
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTrainingGroundActorMixin {

    @Inject(method = "doTick", at = @At("HEAD"))
    private void qihai$pushTickActor(CallbackInfo ci) {
        TrainingGroundIsolation.pushActor((ServerPlayer) (Object) this);
    }

    @Inject(method = "doTick", at = @At("RETURN"))
    private void qihai$popTickActor(CallbackInfo ci) {
        TrainingGroundIsolation.popActor((ServerPlayer) (Object) this);
    }
}
