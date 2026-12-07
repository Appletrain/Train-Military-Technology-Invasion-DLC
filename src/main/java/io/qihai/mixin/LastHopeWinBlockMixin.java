package io.qihai.mixin;

import io.qihai.role.lasthope.LastHopeWinBlockHandler;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.level.ServerLevel;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.OptionalInt;

/**
 * 「最后的希望」存活时拦截自定义胜利与 stopGame，防止旁路结算。
 */
@Mixin(value = RoleUtils.class, remap = false)
public abstract class LastHopeWinBlockMixin {

    @Inject(
            method = "customWinnerWin(Lnet/minecraft/server/level/ServerLevel;Lio/wifi/starrailexpress/game/GameUtils$WinStatus;Ljava/lang/String;Ljava/util/OptionalInt;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void qihai$blockCustomWin(
            ServerLevel serverWorld,
            GameUtils.WinStatus winStatus,
            @Nullable String winnerId,
            @Nullable OptionalInt winnerColor,
            CallbackInfo ci) {
        if (!LastHopeWinBlockHandler.shouldBlockGameEnd(serverWorld)) {
            return;
        }
        if (LastHopeWinBlockHandler.isAllowedCustomWinner(winnerId)) {
            LastHopeWinBlockHandler.beginAllowStopGame();
            return;
        }
        ci.cancel();
    }

    @Inject(
            method = "customWinnerWin(Lnet/minecraft/server/level/ServerLevel;Lio/wifi/starrailexpress/game/GameUtils$WinStatus;Ljava/lang/String;Ljava/util/OptionalInt;)V",
            at = @At("RETURN"),
            remap = false)
    private static void qihai$clearAllowStop(
            ServerLevel serverWorld,
            GameUtils.WinStatus winStatus,
            @Nullable String winnerId,
            @Nullable OptionalInt winnerColor,
            CallbackInfo ci) {
        LastHopeWinBlockHandler.endAllowStopGame();
    }
}
