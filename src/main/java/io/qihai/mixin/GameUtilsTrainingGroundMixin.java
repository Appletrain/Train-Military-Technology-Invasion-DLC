package io.qihai.mixin;

import io.qihai.content.item.TrainingGroundZone;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 训练场框选区内，将玩家视为对局进行中。 */
@Mixin(value = GameUtils.class, remap = false)
public abstract class GameUtilsTrainingGroundMixin {

    @Inject(method = "isGameRunning(Lnet/minecraft/world/entity/player/Player;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void qihai$trainingGroundPlayer(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (TrainingGroundZone.isInsideSimulatedGame(player)) {
            cir.setReturnValue(true);
        }
    }
}
