package io.qihai.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.qihai.role.lasthope.LastHopeWinBlockHandler;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.level.ServerLevel;
import org.agmas.noellesroles.utils.RoleUtils;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

import java.util.OptionalInt;

/**
 * 「最后的希望」存活时拦截自定义胜利与 stopGame，通过 {@code try / finally} 保障异常时必定复位 {@code ALLOW_STOP_GAME}。
 */
@Mixin(value = RoleUtils.class, remap = false)
public abstract class LastHopeWinBlockMixin {

    @WrapMethod(
            method = "customWinnerWin(Lnet/minecraft/server/level/ServerLevel;Lio/wifi/starrailexpress/game/GameUtils$WinStatus;Ljava/lang/String;Ljava/util/OptionalInt;)V",
            remap = false)
    private static void qihai$wrapCustomWin(
            ServerLevel serverWorld,
            GameUtils.WinStatus winStatus,
            @Nullable String winnerId,
            @Nullable OptionalInt winnerColor,
            Operation<Void> original) {
        if (!LastHopeWinBlockHandler.shouldBlockGameEnd(serverWorld)) {
            original.call(serverWorld, winStatus, winnerId, winnerColor);
            return;
        }
        if (!LastHopeWinBlockHandler.isAllowedCustomWinner(winnerId)) {
            return;
        }
        LastHopeWinBlockHandler.beginAllowStopGame();
        try {
            original.call(serverWorld, winStatus, winnerId, winnerColor);
        } finally {
            LastHopeWinBlockHandler.endAllowStopGame();
        }
    }
}

