package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeWinBlockHandler;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 「最后的希望」存活时拦截 {@link GameUtils#stopGame}，挡住 AllowGameEnd 之后的常规结算。
 */
@Mixin(value = GameUtils.class, remap = false)
public abstract class LastHopeStopGameBlockMixin {

    @Inject(method = "stopGame", at = @At("HEAD"), cancellable = true, remap = false)
    private static void qihai$blockStopGame(ServerLevel world, CallbackInfo ci) {
        if (LastHopeWinBlockHandler.shouldBlockGameEnd(world)
                && !LastHopeWinBlockHandler.isStopGameAllowed()) {
            ci.cancel();
        }
    }
}
