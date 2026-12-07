package io.qihai.mixin.client;

import io.qihai.content.item.TrainingGroundZone;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 客户端：本地玩家在训练场内时，视为对局进行中（技能键等 UI）。 */
@Mixin(value = SREGameWorldComponent.class, remap = false)
public abstract class SREGameWorldComponentTrainingGroundMixin {

    @Inject(method = "isRunning", at = @At("HEAD"), cancellable = true, remap = false)
    private void qihai$trainingGroundRunning(CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (TrainingGroundZone.isInsideSimulatedGame(player)) {
            cir.setReturnValue(true);
        }
    }
}
