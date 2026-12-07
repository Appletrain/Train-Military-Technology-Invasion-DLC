package io.qihai.mixin;

import io.qihai.content.entity.TrainingDummyFakePlayer;
import io.wifi.starrailexpress.PlayerJoinUtils;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 训练人偶走 {@code placeNewPlayer} 进表后，不要当真人拉去大厅/旁观点。
 */
@Mixin(PlayerJoinUtils.class)
public abstract class PlayerJoinUtilsTrainingDummyMixin {

    @Inject(method = "onPlayerJoin", at = @At("HEAD"), cancellable = true)
    private static void qihai$skipDummyJoin(ServerPlayer player, CallbackInfo ci) {
        if (player instanceof TrainingDummyFakePlayer) {
            ci.cancel();
        }
    }

    @Inject(method = "adjustPlayerPosition", at = @At("HEAD"), cancellable = true)
    private static void qihai$skipDummyAdjust(ServerPlayer player, CallbackInfo ci) {
        if (player instanceof TrainingDummyFakePlayer) {
            ci.cancel();
        }
    }
}
