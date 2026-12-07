package io.qihai.mixin.client;

import io.qihai.client.TrainingDummyClientSkin;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerTrainingDummySkinMixin {

    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void qihai$dummySkin(CallbackInfoReturnable<PlayerSkin> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        if (TrainingDummyClientSkin.isDummy(self.getGameProfile())) {
            cir.setReturnValue(TrainingDummyClientSkin.skin());
        }
    }
}
