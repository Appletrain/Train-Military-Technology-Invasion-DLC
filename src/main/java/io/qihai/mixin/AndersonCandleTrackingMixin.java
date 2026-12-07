package io.qihai.mixin;

import io.qihai.role.AndersonActivationBeaconHandler;
import io.qihai.role.AndersonEmployeeCandleHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 安德森专属展示实体：不对无关玩家建立实体追踪，
 * 避免 START_TRACKING 早于生成包导致「先移除再生成」仍可见。
 * 覆盖：员工出生点蜡烛、潜伏机器人激活信标。
 */
@Mixin(Entity.class)
public class AndersonCandleTrackingMixin {

    @Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
    private void qihai$hideAndersonMarkers(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (AndersonEmployeeCandleHandler.shouldHideFrom(self, player)
                || AndersonActivationBeaconHandler.shouldHideFrom(self, player)) {
            cir.setReturnValue(false);
        }
    }
}
