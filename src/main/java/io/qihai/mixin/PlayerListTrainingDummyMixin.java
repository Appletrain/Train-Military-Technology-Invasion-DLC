package io.qihai.mixin;

import io.qihai.content.entity.TrainingDummyFakePlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 训练人偶跳过玩家存档。Play 监听替换在 {@link TrainingDummyFakePlayer} 进服后完成，
 * 避免与 Carpet 的 {@code PlayerList} {@code @Redirect} 抢同一处 {@code NEW}。
 */
@Mixin(PlayerList.class)
public abstract class PlayerListTrainingDummyMixin {

    @Inject(method = "load", at = @At("HEAD"))
    private void qihai$fixDummyStartPos(ServerPlayer player, CallbackInfoReturnable<java.util.Optional<CompoundTag>> cir) {
        if (player instanceof TrainingDummyFakePlayer dummy) {
            dummy.fixStartingPosition.run();
        }
    }

    @Inject(method = "save", at = @At("HEAD"), cancellable = true)
    private void qihai$skipDummySave(ServerPlayer player, CallbackInfo ci) {
        if (player instanceof TrainingDummyFakePlayer) {
            ci.cancel();
        }
    }
}
