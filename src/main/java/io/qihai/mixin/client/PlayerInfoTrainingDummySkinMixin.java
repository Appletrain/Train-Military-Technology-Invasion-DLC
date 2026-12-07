package io.qihai.mixin.client;

import com.mojang.authlib.GameProfile;
import io.qihai.client.TrainingDummyClientSkin;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerInfo.class)
public abstract class PlayerInfoTrainingDummySkinMixin {

    @Shadow
    public abstract GameProfile getProfile();

    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void qihai$dummySkin(CallbackInfoReturnable<PlayerSkin> cir) {
        if (TrainingDummyClientSkin.isDummy(getProfile())) {
            cir.setReturnValue(TrainingDummyClientSkin.skin());
        }
    }
}
